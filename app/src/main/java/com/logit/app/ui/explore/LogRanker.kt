package com.logit.app.ui.explore

import com.logit.app.data.model.LogEntry
import kotlin.math.pow
import kotlin.random.Random

/**
 * [LogRanker] provides ranking and sorting utilities for [LogEntry] lists in the explore feature.
 *
 * Ranking rules:
 * - A Log's score is its [LogEntry.saveCount] (there are no likes).
 * - [median]: Calculates the median of a list of integers (0.0 for empty, average of middle two for even length).
 * - [lesserKnownIds]: Returns the IDs of logs whose save count is at or below the median save count.
 * - [sort]: Sorts logs according to a given [SortOrder]:
 *   - [SortOrder.LATEST]: Sorted by [LogEntry.createdAt] descending.
 *   - [SortOrder.FEWEST_SAVES]: Sorted by [LogEntry.saveCount] ascending, then [LogEntry.createdAt] descending.
 *   - [SortOrder.MOST_SAVES]: Sorted by [LogEntry.saveCount] descending, then [LogEntry.createdAt] descending.
 *   - [SortOrder.LESSER_KNOWN]: A weighted shuffle using exponential weighting.
 *     Lesser-known logs (saveCount <= median) receive a weight of [LESSER_KNOWN_WEIGHT] (3.0),
 *     while other logs receive a weight of 1.0. For each log, a key is computed as
 *     `random.nextDouble().pow(1.0 / weight)`, and logs are sorted by key from largest to smallest.
 */
object LogRanker {

    const val LESSER_KNOWN_WEIGHT: Double = 3.0

    /**
     * Computes the median of a list of integers.
     * Returns 0.0 for an empty list.
     * For an even list, returns the average of the two middle values.
     */
    fun median(values: List<Int>): Double {
        if (values.isEmpty()) return 0.0
        val sorted = values.sorted()
        val size = sorted.size
        return if (size % 2 == 1) {
            sorted[size / 2].toDouble()
        } else {
            (sorted[size / 2 - 1] + sorted[size / 2]) / 2.0
        }
    }

    /**
     * Returns the IDs of logs with [LogEntry.saveCount] at or below the median save count of the provided list.
     */
    fun lesserKnownIds(logs: List<LogEntry>): List<String> {
        if (logs.isEmpty()) return emptyList()
        val saveCounts = logs.map { it.saveCount }
        val med = median(saveCounts)
        return logs.filter { it.saveCount <= med }.map { it.id }
    }

    /**
     * Sorts a list of logs according to the specified [SortOrder].
     * - LATEST: createdAt descending
     * - FEWEST_SAVES: saveCount ascending, then createdAt descending
     * - MOST_SAVES: saveCount descending, then createdAt descending
     * - LESSER_KNOWN: weighted shuffle using weights 3.0 for lesser-known logs and 1.0 for others.
     */
    fun sort(
        logs: List<LogEntry>,
        order: SortOrder,
        random: Random = Random.Default
    ): List<LogEntry> {
        return when (order) {
            SortOrder.LATEST -> logs.sortedByDescending { it.createdAt }
            SortOrder.FEWEST_SAVES -> logs.sortedWith(compareBy<LogEntry> { it.saveCount }.thenByDescending { it.createdAt })
            SortOrder.MOST_SAVES -> logs.sortedWith(compareByDescending<LogEntry> { it.saveCount }.thenByDescending { it.createdAt })
            SortOrder.LESSER_KNOWN -> weightedShuffle(logs, random)
        }
    }

    private fun weightedShuffle(logs: List<LogEntry>, random: Random): List<LogEntry> {
        val lesserIds = lesserKnownIds(logs).toSet()
        return logs.map { log ->
            val weight = if (log.id in lesserIds) LESSER_KNOWN_WEIGHT else 1.0
            log to random.nextDouble().pow(1.0 / weight)
        }.sortedByDescending { it.second }
            .map { it.first }
    }
}

enum class SortOrder {
    LESSER_KNOWN,
    LATEST,
    FEWEST_SAVES,
    MOST_SAVES
}
