package com.logit.app.ui.explore

import com.logit.app.data.model.LogEntry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class LogRankerTest {

    private fun createLog(id: String, saveCount: Int, createdAt: Long): LogEntry {
        return LogEntry(
            id = id,
            authorId = "author1",
            authorName = "Test",
            title = "Title $id",
            saveCount = saveCount,
            createdAt = createdAt
        )
    }

    @Test
    fun testMedianEmpty() {
        assertEquals(0.0, LogRanker.median(emptyList()), 1e-6)
    }

    @Test
    fun testMedianOdd() {
        assertEquals(3.0, LogRanker.median(listOf(1, 5, 3)), 1e-6)
    }

    @Test
    fun testMedianEven() {
        assertEquals(2.5, LogRanker.median(listOf(1, 2, 3, 4)), 1e-6)
    }

    @Test
    fun testLesserKnownIds() {
        val logs = listOf(
            createLog("1", 0, 100L),
            createLog("2", 10, 200L),
            createLog("3", 5, 150L)
        )
        // saveCounts: 0, 5, 10. median: 5.0.
        // <= 5.0: saveCounts 0 and 5 (ids "1" and "3").
        val ids = LogRanker.lesserKnownIds(logs)
        assertEquals(setOf("1", "3"), ids.toSet())
    }

    @Test
    fun testSortLatest() {
        val logs = listOf(
            createLog("1", 0, 100L),
            createLog("2", 10, 300L),
            createLog("3", 5, 200L)
        )
        val sorted = LogRanker.sort(logs, SortOrder.LATEST)
        assertEquals(listOf("2", "3", "1"), sorted.map { it.id })
    }

    @Test
    fun testSortFewestSaves() {
        val logs = listOf(
            createLog("1", 5, 100L),
            createLog("2", 2, 300L),
            createLog("3", 2, 400L),
            createLog("4", 10, 200L)
        )
        // saveCounts: 2 (createdAt 400, 300), 5 (createdAt 100), 10 (createdAt 200)
        // Ties in saveCount (2): createdAt descending -> "3" (400) before "2" (300).
        val sorted = LogRanker.sort(logs, SortOrder.FEWEST_SAVES)
        assertEquals(listOf("3", "2", "1", "4"), sorted.map { it.id })
    }

    @Test
    fun testSortMostSaves() {
        val logs = listOf(
            createLog("1", 5, 100L),
            createLog("2", 10, 300L),
            createLog("3", 10, 400L),
            createLog("4", 2, 200L)
        )
        // saveCounts: 10 (createdAt 400, 300), 5 (createdAt 100), 2 (createdAt 200)
        // Ties in saveCount (10): createdAt descending -> "3" (400) before "2" (300).
        val sorted = LogRanker.sort(logs, SortOrder.MOST_SAVES)
        assertEquals(listOf("3", "2", "1", "4"), sorted.map { it.id })
    }

    @Test
    fun testSortLesserKnownWeightedShuffle() {
        val logs = listOf(
            createLog("1", 0, 100L),
            createLog("2", 100, 200L)
        )
        val sorted = LogRanker.sort(logs, SortOrder.LESSER_KNOWN, Random(42))
        assertEquals(2, sorted.size)
        assertTrue(sorted.any { it.id == "1" })
        assertTrue(sorted.any { it.id == "2" })
    }
}
