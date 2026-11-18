package com.logit.app.ui.explore

import com.logit.app.data.model.LogEntry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class LogRankerTest {

    private fun minimalLog(id: String, saveCount: Int = 0, createdAt: Long = 0L): LogEntry {
        return LogEntry(
            id = id,
            authorId = "author1",
            authorName = "Author",
            title = "Title $id",
            saveCount = saveCount,
            createdAt = createdAt
        )
    }

    @Test
    fun medianOfOddAndEvenLists() {
        assertEquals(0.0, LogRanker.median(emptyList()), 1e-6)
        assertEquals(3.0, LogRanker.median(listOf(1, 3, 5)), 1e-6)
        assertEquals(2.5, LogRanker.median(listOf(1, 2, 3, 4)), 1e-6)
    }

    @Test
    fun lesserKnownIsAtOrBelowMedian() {
        val logs = listOf(
            minimalLog("a", saveCount = 0),
            minimalLog("b", saveCount = 2),
            minimalLog("c", saveCount = 10),
            minimalLog("d", saveCount = 50)
        )
        // Save counts: 0, 2, 10, 50. Median of (0, 2, 10, 50) is (2 + 10) / 2 = 6.0.
        // Logs at or below median (<= 6.0) are "a" (0) and "b" (2).
        val ids = LogRanker.lesserKnownIds(logs)
        assertEquals(setOf("a", "b"), ids.toSet())
    }

    @Test
    fun latestAndSaveSorts() {
        val logs = listOf(
            minimalLog("1", saveCount = 5, createdAt = 100L),
            minimalLog("2", saveCount = 2, createdAt = 300L),
            minimalLog("3", saveCount = 10, createdAt = 200L)
        )

        // LATEST: createdAt descending -> 2 (300), 3 (200), 1 (100)
        val latest = LogRanker.sort(logs, SortOrder.LATEST)
        assertEquals(listOf("2", "3", "1"), latest.map { it.id })

        // FEWEST_SAVES: saveCount ascending, then createdAt descending -> 2 (save 2), 1 (save 5), 3 (save 10)
        val fewest = LogRanker.sort(logs, SortOrder.FEWEST_SAVES)
        assertEquals(listOf("2", "1", "3"), fewest.map { it.id })

        // MOST_SAVES: saveCount descending, then createdAt descending -> 3 (save 10), 1 (save 5), 2 (save 2)
        val most = LogRanker.sort(logs, SortOrder.MOST_SAVES)
        assertEquals(listOf("3", "1", "2"), most.map { it.id })
    }

    @Test
    fun shuffleKeepsEveryLogExactlyOnce() {
        val logs = (1..20).map { minimalLog("log_$it", saveCount = it * 5) }
        val sorted = LogRanker.sort(logs, SortOrder.LESSER_KNOWN, Random(7))
        assertEquals(logs.size, sorted.size)
        assertEquals(logs.map { it.id }.toSet(), sorted.map { it.id }.toSet())
    }

    @Test
    fun lesserKnownComesFirstAboutThreeTimesInFour() {
        // Reason: P = E[u^(1/3)] = 3/4.
        // Quiet log has saveCount = 0 (weight 3.0, key = U_q^(1/3)).
        // Active log has saveCount = 100 (weight 1.0, key = U_a).
        // Quiet log comes first if U_q^(1/3) > U_a => U_q > U_a^3.
        // Probability P(U_q > U_a^3) = int_0^1 (1 - x^3) dx = 3/4 = 0.75.
        val quiet = minimalLog("quiet", saveCount = 0)
        val active = minimalLog("active", saveCount = 100)
        val logs = listOf(quiet, active)

        val trials = 20000
        var quietFirstCount = 0
        val random = Random(42)

        repeat(trials) {
            val sorted = LogRanker.sort(logs, SortOrder.LESSER_KNOWN, random)
            if (sorted.first().id == "quiet") {
                quietFirstCount++
            }
        }

        val ratio = quietFirstCount.toDouble() / trials
        // Must be between 73% (0.73) and 77% (0.77)
        assertTrue("Ratio $ratio should be between 0.73 and 0.77", ratio in 0.73..0.77)
    }
}
