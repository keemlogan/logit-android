package com.logit.app.data.sample

import com.logit.app.data.LogRepository
import com.logit.app.data.model.GeoPoint
import com.logit.app.data.model.LogEntry
import com.logit.app.data.model.Spot
import com.logit.app.data.model.Visibility
import com.logit.app.util.routeLength
import java.time.LocalDateTime
import java.time.ZoneOffset

class SampleLogRepository : LogRepository {
    override suspend fun publicLogs(countryCode: String): List<LogEntry> {
        return SampleLogs.all.filter {
            it.visibility == Visibility.PUBLIC && it.countryCode.equals(countryCode, ignoreCase = true)
        }
    }

    override suspend fun feedLogs(viewerId: String): List<LogEntry> {
        return SampleLogs.all.filter { log ->
            val isOwner = log.authorId == viewerId
            if (isOwner) {
                true
            } else if (log.visibility == Visibility.ONLY_ME) {
                false
            } else {
                val followsAuthor = SampleFollows.doesFollow(viewerId, log.authorId)
                val isMutual = SampleFollows.isMutual(viewerId, log.authorId)
                when (log.visibility) {
                    Visibility.PUBLIC, Visibility.FOLLOWERS -> followsAuthor
                    Visibility.FRIENDS -> isMutual
                    else -> false
                }
            }
        }.sortedByDescending { it.createdAt }
    }

    override suspend fun profileLogs(viewerId: String, authorId: String): List<LogEntry> {
        val isOwner = viewerId == authorId
        return SampleLogs.all.filter { log ->
            if (log.authorId != authorId) return@filter false
            if (isOwner) {
                true
            } else {
                when (log.visibility) {
                    Visibility.PUBLIC -> true
                    Visibility.FOLLOWERS -> SampleFollows.doesFollow(viewerId, authorId)
                    Visibility.FRIENDS -> SampleFollows.isMutual(viewerId, authorId)
                    Visibility.ONLY_ME -> false
                }
            }
        }.sortedByDescending { it.createdAt }
    }

    override suspend fun log(id: String): LogEntry? {
        return SampleLogs.all.find { it.id == id }
    }

    override suspend fun publish(log: LogEntry): Boolean {
        SampleLogs.add(log)
        return true
    }

    override suspend fun update(log: LogEntry): Boolean {
        SampleLogs.update(log)
        return true
    }
}

object SampleLogs {
    private val BASE = LocalDateTime.of(2026, 10, 14, 0, 0).toInstant(ZoneOffset.ofHours(9)).toEpochMilli()
    private const val DAY = 1000L * 60 * 60 * 24

    private fun log(
        id: String,
        authorId: String,
        authorName: String,
        title: String,
        caption: String = "",
        tags: List<String> = emptyList(),
        countryCode: String,
        area: String = "",
        spots: List<Spot>,
        startedAt: Long,
        endedAt: Long,
        saveCount: Int = 0,
        visibility: Visibility = Visibility.PUBLIC,
        createdAt: Long = startedAt
    ): LogEntry {
        val timedSpots = if (spots.isEmpty()) {
            emptyList()
        } else if (spots.size == 1) {
            listOf(spots[0].copy(time = startedAt))
        } else {
            val duration = endedAt - startedAt
            spots.mapIndexed { index, spot ->
                val time = startedAt + (duration * index / (spots.size - 1))
                spot.copy(time = time)
            }
        }
        val route = timedSpots.map { it.location }
        val distance = routeLength(route)
        return LogEntry(
            id = id,
            authorId = authorId,
            authorName = authorName,
            title = title,
            caption = caption,
            tags = tags,
            countryCode = countryCode,
            area = area,
            route = route,
            segments = emptyList(),
            spots = timedSpots,
            startedAt = startedAt,
            endedAt = endedAt,
            distanceMeters = distance,
            visibility = visibility,
            saveCount = saveCount,
            createdAt = createdAt
        )
    }

    private val initialLogs: List<LogEntry> = listOf(
        // --- FEED SPECIFIC LOGS (FOLLOWERS & FRIENDS) ---
        log(
            id = "feed-carlos-friends",
            authorId = "user_carlos",
            authorName = "Carlos Santos",
            title = "Palawan Secret Cove",
            caption = "Sharing a quiet sunset spot with close friends.",
            tags = listOf("beach", "sunset"),
            countryCode = "PH",
            area = "Palawan",
            spots = listOf(
                Spot(title = "Secret Cove", location = GeoPoint(11.0, 119.0))
            ),
            startedAt = BASE - 3 * DAY,
            endedAt = BASE - 3 * DAY + 3600_000L,
            saveCount = 5,
            visibility = Visibility.FRIENDS,
            createdAt = BASE - 3 * DAY
        ),
        log(
            id = "feed-followers-1",
            authorId = "user_minji",
            authorName = "Minji Kim",
            title = "Hidden Alleyway Bakery Walk",
            caption = "Found a wonderful bakery tucked away in the backstreets.",
            tags = listOf("bakery", "food", "explore"),
            countryCode = "KR",
            area = "Mapo-gu",
            spots = listOf(
                Spot(title = "Secret Bakery", location = GeoPoint(37.555, 126.920))
            ),
            startedAt = BASE - 2 * DAY,
            endedAt = BASE - 2 * DAY + 2 * 3600_000L,
            saveCount = 15,
            visibility = Visibility.FOLLOWERS,
            createdAt = BASE - 2 * DAY
        ),
        log(
            id = "feed-friends-1",
            authorId = "user_junho",
            authorName = "Junho Park",
            title = "Late Night Rooftop Jam Session",
            caption = "Acoustic tunes with close friends under the stars.",
            tags = listOf("music", "friends", "night"),
            countryCode = "KR",
            area = "Hongdae",
            spots = listOf(
                Spot(title = "Rooftop Studio", location = GeoPoint(37.558, 126.925))
            ),
            startedAt = BASE - 1 * DAY + 3600_000L,
            endedAt = BASE - 1 * DAY + 4 * 3600_000L,
            saveCount = 30,
            visibility = Visibility.FRIENDS,
            createdAt = BASE - 1 * DAY + 3600_000L
        ),
        log(
            id = "feed-followers-2",
            authorId = "user_dajung",
            authorName = "Dajung Jung",
            title = "Morning Coffee & Coastal Breeze",
            caption = "Starting the morning with an ocean view coffee.",
            tags = listOf("cafe", "ocean", "morning"),
            countryCode = "KR",
            area = "Haeundae",
            spots = listOf(
                Spot(title = "Ocean Cafe", location = GeoPoint(35.160, 129.165))
            ),
            startedAt = BASE - 1 * DAY,
            endedAt = BASE - 1 * DAY + 2 * 3600_000L,
            saveCount = 12,
            visibility = Visibility.FOLLOWERS,
            createdAt = BASE - 1 * DAY
        ),

        // --- KOREA (9 logs: Seoul, Jeju, Busan) ---
        log(
            id = "kr-seoul-1",
            authorId = "user_minji",
            authorName = "Minji Kim",
            title = "Royal Palaces & Bukchon Hanok Walk",
            caption = "Strolling through history in the heart of Seoul.",
            tags = listOf("history", "culture", "walking"),
            countryCode = "KR",
            area = "Jongno-gu",
            spots = listOf(
                Spot(title = "Gyeongbokgung Palace", location = GeoPoint(37.5796, 126.9770)),
                Spot(title = "Bukchon Hanok Village", location = GeoPoint(37.5826, 126.9830)),
                Spot(title = "Insadong Cultural Street", location = GeoPoint(37.5714, 126.9855))
            ),
            startedAt = BASE - 10 * DAY,
            endedAt = BASE - 10 * DAY + 4 * 3600_000L,
            saveCount = 42
        ),
        log(
            id = "kr-seoul-2",
            authorId = "user_junho",
            authorName = "Junho Park",
            title = "Hongdae Indie Scene & Nightlife",
            caption = "Live busking and cozy cafes in Hongdae.",
            tags = listOf("music", "nightlife", "cafe"),
            countryCode = "KR",
            area = "Mapo-gu",
            spots = listOf(
                Spot(title = "Hongik Univ Station", location = GeoPoint(37.5572, 126.9245)),
                Spot(title = "Yeonnam-dong Park", location = GeoPoint(37.5623, 126.9234))
            ),
            startedAt = BASE - 8 * DAY,
            endedAt = BASE - 8 * DAY + 5 * 3600_000L,
            saveCount = 12
        ),
        log(
            id = "kr-seoul-3",
            authorId = "user_sora",
            authorName = "Sora Lee",
            title = "Myeongdong Street Food & N Seoul Tower",
            caption = "Tasting street snacks and viewing the night skyline.",
            tags = listOf("food", "cityview", "shopping"),
            countryCode = "KR",
            area = "Jung-gu",
            spots = listOf(
                Spot(title = "Myeongdong Station", location = GeoPoint(37.5609, 126.9863)),
                Spot(title = "N Seoul Tower", location = GeoPoint(37.5512, 126.9882))
            ),
            startedAt = BASE - 6 * DAY,
            endedAt = BASE - 6 * DAY + 3 * 3600_000L,
            saveCount = 87
        ),
        log(
            id = "kr-seoul-4",
            authorId = "user_minji",
            authorName = "Minji Kim",
            title = "Han River Sunset & Picnic",
            caption = "Chilling by the Han river with ramyeon and sunset.",
            tags = listOf("nature", "sunset", "relax"),
            countryCode = "KR",
            area = "Yeongdeungpo-gu",
            spots = listOf(
                Spot(title = "Yeouinaru Park", location = GeoPoint(37.5273, 126.9328)),
                Spot(title = "Somvitseom Islands", location = GeoPoint(37.5118, 126.9918))
            ),
            startedAt = BASE - 5 * DAY,
            endedAt = BASE - 5 * DAY + 4 * 3600_000L,
            saveCount = 25
        ),
        log(
            id = "kr-busan-1",
            authorId = "user_dajung",
            authorName = "Dajung Jung",
            title = "Haeundae Beach & Coastal Walk",
            caption = "Ocean breeze and Haeundae blue line park.",
            tags = listOf("beach", "ocean", "walk"),
            countryCode = "KR",
            area = "Haeundae",
            spots = listOf(
                Spot(title = "Haeundae Beach", location = GeoPoint(35.1587, 129.1603)),
                Spot(title = "Dalmaji Hill", location = GeoPoint(35.1614, 129.1764)),
                Spot(title = "Haedong Yonggungsa Temple", location = GeoPoint(35.1959, 129.2234))
            ),
            startedAt = BASE - 9 * DAY,
            endedAt = BASE - 9 * DAY + 6 * 3600_000L,
            saveCount = 68
        ),
        log(
            id = "kr-busan-2",
            authorId = "user_dajung",
            authorName = "Dajung Jung",
            title = "Gamcheon Culture Village & Seafood",
            caption = "Colorful alleys and fresh seafood at Jagalchi.",
            tags = listOf("art", "culture", "seafood"),
            countryCode = "KR",
            area = "Jung-gu",
            spots = listOf(
                Spot(title = "Gamcheon Culture Village", location = GeoPoint(35.0975, 129.0107)),
                Spot(title = "Jagalchi Fish Market", location = GeoPoint(35.0978, 129.0305)),
                Spot(title = "BIFF Square", location = GeoPoint(35.0988, 129.0267))
            ),
            startedAt = BASE - 7 * DAY,
            endedAt = BASE - 7 * DAY + 5 * 3600_000L,
            saveCount = 53
        ),
        log(
            id = "kr-busan-3",
            authorId = "user_junho",
            authorName = "Junho Park",
            title = "Busan Station to Centum City Express",
            caption = "Quick tour of modern Busan hubs.",
            tags = listOf("city", "transit"),
            countryCode = "KR",
            area = "Busanjin-gu",
            spots = listOf(
                Spot(title = "Busan Station", location = GeoPoint(35.1150, 129.0422)),
                Spot(title = "Centum City Shinsegae", location = GeoPoint(35.1693, 129.1328))
            ),
            startedAt = BASE - 4 * DAY,
            endedAt = BASE - 4 * DAY + 2 * 3600_000L,
            saveCount = 3
        ),
        log(
            id = "kr-jeju-1",
            authorId = "user_sora",
            authorName = "Sora Lee",
            title = "Jeju Sunrise Peak & Seopjikoji",
            caption = "Breathtaking volcanic crater sunrise on Jeju island.",
            tags = listOf("island", "sunrise", "hiking"),
            countryCode = "KR",
            area = "Seogwipo",
            spots = listOf(
                Spot(title = "Seongsan Ilchulbong", location = GeoPoint(33.4587, 126.9426)),
                Spot(title = "Seopjikoji Coast", location = GeoPoint(33.4243, 126.9287))
            ),
            startedAt = BASE - 12 * DAY,
            endedAt = BASE - 12 * DAY + 5 * 3600_000L,
            saveCount = 74
        ),
        log(
            id = "kr-jeju-2",
            authorId = "user_minji",
            authorName = "Minji Kim",
            title = "Jeju West Coast Cafe & Beach Drive",
            caption = "Emerald waters and relaxing seaside cafes.",
            tags = listOf("cafe", "beach", "drive"),
            countryCode = "KR",
            area = "Aewol-eup",
            spots = listOf(
                Spot(title = "Hyeopjae Beach", location = GeoPoint(33.3941, 126.2394)),
                Spot(title = "Aewol Cafe Street", location = GeoPoint(33.4651, 126.3117))
            ),
            startedAt = BASE - 11 * DAY,
            endedAt = BASE - 11 * DAY + 4 * 3600_000L,
            saveCount = 19
        ),

        // --- PHILIPPINES (3 logs: ph-manila, ph-cebu, ph-loop) ---
        log(
            id = "ph-manila",
            authorId = "user_carlos",
            authorName = "Carlos Santos",
            title = "Manila Heritage & Modern BGC",
            caption = "From Spanish colonial history in Intramuros to modern Bonifacio Global City.",
            tags = listOf("history", "modern", "city"),
            countryCode = "PH",
            area = "Intramuros",
            spots = listOf(
                Spot(title = "Intramuros", location = GeoPoint(14.5995, 120.9794)),
                Spot(title = "Rizal Park", location = GeoPoint(14.5826, 120.9785)),
                Spot(title = "BGC High Street", location = GeoPoint(14.5529, 121.0508))
            ),
            startedAt = BASE - 15 * DAY,
            endedAt = BASE - 15 * DAY + 6 * 3600_000L,
            saveCount = 34
        ),
        log(
            id = "ph-cebu",
            authorId = "user_maria",
            authorName = "Maria Cruz",
            title = "Cebu City Culture & Mountain View",
            caption = "Exploring Magellan's cross and overlooking Cebu from Temple of Leah.",
            tags = listOf("culture", "view", "heritage"),
            countryCode = "PH",
            area = "Cebu City",
            spots = listOf(
                Spot(title = "Magellan's Cross", location = GeoPoint(10.2933, 123.9015)),
                Spot(title = "Basilica del Santo Niño", location = GeoPoint(10.2938, 123.9008)),
                Spot(title = "Temple of Leah", location = GeoPoint(10.3644, 123.8642))
            ),
            startedAt = BASE - 13 * DAY,
            endedAt = BASE - 13 * DAY + 5 * 3600_000L,
            saveCount = 7
        ),
        log(
            id = "ph-loop",
            authorId = "user_carlos",
            authorName = "Carlos Santos",
            title = "Palawan Two-Week Island Loop",
            caption = "An epic two-week expedition across Palawan from Puerto Princesa to El Nido and Coron.",
            tags = listOf("adventure", "island", "nature", "expedition"),
            countryCode = "PH",
            area = "Palawan",
            spots = listOf(
                Spot(title = "Puerto Princesa Subterranean River", location = GeoPoint(10.1927, 118.9272)),
                Spot(title = "El Nido Nacpan Beach", location = GeoPoint(11.2721, 119.4087)),
                Spot(title = "Coron Kayangan Lake", location = GeoPoint(11.9995, 120.2075))
            ),
            startedAt = BASE - 30 * DAY,
            endedAt = BASE - 16 * DAY,
            saveCount = 0
        )
    )

    private val mutableAll = initialLogs.toMutableList()

    val all: List<LogEntry>
        get() = mutableAll

    fun add(log: LogEntry) {
        mutableAll.add(0, log)
    }

    fun update(log: LogEntry) {
        val index = mutableAll.indexOfFirst { it.id == log.id }
        if (index != -1) {
            mutableAll[index] = log
        } else {
            mutableAll.add(0, log)
        }
    }
}
