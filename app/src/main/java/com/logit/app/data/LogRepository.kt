package com.logit.app.data

import com.logit.app.data.model.LogEntry

/**
 * Screens only know this interface so sample data can later be swapped for Firestore.
 */
interface LogRepository {
    suspend fun publicLogs(countryCode: String): List<LogEntry>
    suspend fun feedLogs(viewerId: String): List<LogEntry>
    suspend fun profileLogs(viewerId: String, authorId: String): List<LogEntry>
    suspend fun log(id: String): LogEntry?
    suspend fun publish(log: LogEntry): Boolean
    suspend fun update(log: LogEntry): Boolean
}
