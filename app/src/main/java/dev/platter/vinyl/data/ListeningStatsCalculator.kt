package dev.platter.vinyl.data

import dev.platter.vinyl.model.AlbumCrate
import dev.platter.vinyl.model.ArtistStat
import dev.platter.vinyl.model.DayOfWeekStat
import dev.platter.vinyl.model.GenreStat
import dev.platter.vinyl.model.HourOfDayStat
import dev.platter.vinyl.model.ListeningStatsState
import dev.platter.vinyl.model.Track
import dev.platter.vinyl.model.TrackStat
import java.time.Instant
import java.time.ZoneId

/**
 * Pure Kotlin analytics engine converting raw [ListeningEventEntity] rows into the full
 * [ListeningStatsState] dashboard:
 * - Total listening time, today's listening time, daily average
 * - Longest streak & current streak (consecutive calendar days)
 * - Longest continuous sitting (consecutive spins separated by <= 15 minutes)
 * - 7-day Mon–Sun breakdown + peak day
 * - 24-hour breakdown + peak hour & time-of-day window label
 * - Top songs, top genres (with percentage share), favorite artists, and new favorite songs
 */
object ListeningStatsCalculator {

    const val MAX_SESSION_GAP_MS = 15L * 60L * 1000L
    private const val THIRTY_DAYS_SEC = 30L * 24L * 60L * 60L

    private val DAY_SPECS = listOf(
        Triple(1, "Mon", "Monday"),
        Triple(2, "Tue", "Tuesday"),
        Triple(3, "Wed", "Wednesday"),
        Triple(4, "Thu", "Thursday"),
        Triple(5, "Fri", "Friday"),
        Triple(6, "Sat", "Saturday"),
        Triple(7, "Sun", "Sunday")
    )

    private data class ComputedSitting(
        val startedAtMs: Long,
        val endedAtMs: Long,
        val totalListenMs: Long,
        val trackCount: Int,
        val startDayOfWeek: Int
    )

    fun compute(
        events: List<ListeningEventEntity>,
        tracksById: Map<Long, Track> = emptyMap(),
        albumsById: Map<Long, AlbumCrate> = emptyMap(),
        favoriteIds: Set<Long> = emptySet(),
        nowMs: Long = System.currentTimeMillis(),
        zoneId: ZoneId = ZoneId.systemDefault(),
        maxSessionGapMs: Long = MAX_SESSION_GAP_MS
    ): ListeningStatsState {
        if (events.isEmpty()) {
            return ListeningStatsState(
                dayOfWeekBreakdown = DAY_SPECS.map { (d, short, full) ->
                    DayOfWeekStat(d, short, full, totalListenMs = 0L, sessionCount = 0)
                },
                hourOfDayBreakdown = (0..23).map { HourOfDayStat(it, 0L) }
            )
        }

        val sortedEvents = events.sortedBy { it.startedAtMs }
        val totalListenMs = sortedEvents.sumOf { it.durationListenedMs.coerceAtLeast(0L) }
        val totalPlays = sortedEvents.size

        val todayEpochDay = Instant.ofEpochMilli(nowMs).atZone(zoneId).toLocalDate().toEpochDay()
        val todayListenMs = sortedEvents
            .filter { it.epochDay == todayEpochDay }
            .sumOf { it.durationListenedMs.coerceAtLeast(0L) }

        val activeDaysSorted = sortedEvents
            .groupBy { it.epochDay }
            .filterValues { dayEvents -> dayEvents.sumOf { it.durationListenedMs.coerceAtLeast(0L) } > 0L }
            .keys
            .sorted()

        val dailyAverageMs = if (activeDaysSorted.isNotEmpty()) {
            totalListenMs / activeDaysSorted.size
        } else {
            0L
        }

        val (longestStreak, currentStreak) = computeStreaks(activeDaysSorted, todayEpochDay)

        // Merge consecutive spins with <= 15-minute gap into continuous sittings.
        val sittings = mergeIntoSittings(sortedEvents, maxSessionGapMs)
        val longestSitting = sittings.maxByOrNull { it.totalListenMs }

        // Day-of-week breakdown (1=Mon..7=Sun)
        val dayListenMap = LongArray(8)
        val daySittingCounts = IntArray(8)
        sortedEvents.forEach { ev ->
            val d = ev.dayOfWeek.coerceIn(1, 7)
            dayListenMap[d] += ev.durationListenedMs.coerceAtLeast(0L)
        }
        sittings.forEach { sitting ->
            val d = sitting.startDayOfWeek.coerceIn(1, 7)
            daySittingCounts[d]++
        }
        val dayBreakdown = DAY_SPECS.map { (d, short, full) ->
            DayOfWeekStat(
                dayOfWeek = d,
                shortLabel = short,
                fullLabel = full,
                totalListenMs = dayListenMap[d],
                sessionCount = daySittingCounts[d]
            )
        }
        val peakDay = dayBreakdown.maxByOrNull { it.totalListenMs }?.takeIf { it.totalListenMs > 0L }

        // Hour-of-day breakdown (0..23)
        val hourListenMap = LongArray(24)
        sortedEvents.forEach { ev ->
            val h = ev.hourOfDay.coerceIn(0, 23)
            hourListenMap[h] += ev.durationListenedMs.coerceAtLeast(0L)
        }
        val hourBreakdown = (0..23).map { h -> HourOfDayStat(hour = h, totalListenMs = hourListenMap[h]) }
        val peakHourStat = hourBreakdown.maxByOrNull { it.totalListenMs }?.takeIf { it.totalListenMs > 0L }
        val peakHour = peakHourStat?.hour ?: -1
        val peakTimeWindowLabel = if (peakHour >= 0) formatPeakTimeWindow(peakHour) else "—"

        // Top songs
        val songStats = sortedEvents
            .groupBy { it.trackId }
            .map { (trackId, trackEvents) ->
                val rep = trackEvents.last()
                val resolvedTrack = tracksById[trackId]?.copy(playCount = trackEvents.size)
                    ?: Track(
                        id = trackId,
                        title = rep.title.ifBlank { "Untitled Track" },
                        artist = rep.artist.ifBlank { "Unknown Artist" },
                        album = rep.album.ifBlank { "Unknown Album" },
                        albumId = -1L,
                        durationMs = trackEvents.maxOf { it.durationListenedMs }.coerceAtLeast(0L),
                        trackNumber = 0,
                        contentUri = "",
                        genre = rep.genre,
                        playCount = trackEvents.size,
                        isFavorite = trackId in favoriteIds
                    )
                TrackStat(
                    track = resolvedTrack,
                    playCount = trackEvents.size,
                    totalListenMs = trackEvents.sumOf { it.durationListenedMs.coerceAtLeast(0L) },
                    lastPlayedAtMs = trackEvents.maxOf { it.startedAtMs }
                )
            }
            .sortedWith(compareByDescending<TrackStat> { it.totalListenMs }.thenByDescending { it.playCount })

        val topSongs = songStats.take(10)

        // New favorite songs: tracks added within the last 30 days OR favorited, ranked by plays & recency.
        val nowSec = nowMs / 1000L
        val newFavoriteSongs = songStats
            .filter { stat ->
                val isRecentAddition = stat.track.dateAddedSec > 0L &&
                    stat.track.dateAddedSec >= (nowSec - THIRTY_DAYS_SEC)
                val isFavorited = stat.track.id in favoriteIds || stat.track.isFavorite
                (isRecentAddition || isFavorited) && stat.playCount >= 1
            }
            .sortedWith(
                compareByDescending<TrackStat> { it.playCount }
                    .thenByDescending { it.lastPlayedAtMs }
            )
            .take(10)

        // Favorite artists
        val artistStats = sortedEvents
            .groupBy { it.artist.ifBlank { "Unknown Artist" } }
            .map { (artistName, artistEvents) ->
                val sampleTrack = artistEvents.firstNotNullOfOrNull { tracksById[it.trackId] }
                val sampleAlbum = sampleTrack?.let { albumsById[it.albumId] }
                ArtistStat(
                    artist = artistName,
                    playCount = artistEvents.size,
                    totalListenMs = artistEvents.sumOf { it.durationListenedMs.coerceAtLeast(0L) },
                    coverArtUri = sampleAlbum?.displayArtUri ?: sampleTrack?.displayArtUri,
                    seedColorArgb = sampleAlbum?.vibrantColorArgb ?: sampleAlbum?.dominantColorArgb
                )
            }
            .sortedWith(compareByDescending<ArtistStat> { it.totalListenMs }.thenByDescending { it.playCount })
            .take(8)

        // Top genres
        val topGenres = sortedEvents
            .groupBy { it.genre.trim().ifBlank { "Unknown Genre" } }
            .map { (genre, genreEvents) ->
                val ms = genreEvents.sumOf { it.durationListenedMs.coerceAtLeast(0L) }
                val share = if (totalListenMs > 0L) {
                    (ms.toFloat() * 100f / totalListenMs.toFloat()).coerceIn(0f, 100f)
                } else 0f
                GenreStat(
                    genre = genre,
                    playCount = genreEvents.size,
                    totalListenMs = ms,
                    sharePercent = share
                )
            }
            .sortedWith(compareByDescending<GenreStat> { it.totalListenMs }.thenByDescending { it.playCount })
            .take(8)

        return ListeningStatsState(
            totalListenMs = totalListenMs,
            todayListenMs = todayListenMs,
            dailyAverageMs = dailyAverageMs,
            longestStreakDays = longestStreak,
            currentStreakDays = currentStreak,
            longestSittingMs = longestSitting?.totalListenMs ?: 0L,
            longestSittingTrackCount = longestSitting?.trackCount ?: 0,
            longestSittingDateMs = longestSitting?.startedAtMs ?: 0L,
            peakDayLabel = peakDay?.fullLabel ?: "—",
            peakDayListenMs = peakDay?.totalListenMs ?: 0L,
            peakHour = peakHour,
            peakTimeWindowLabel = peakTimeWindowLabel,
            topSongs = topSongs,
            topGenres = topGenres,
            favoriteArtists = artistStats,
            newFavoriteSongs = newFavoriteSongs,
            dayOfWeekBreakdown = dayBreakdown,
            hourOfDayBreakdown = hourBreakdown,
            totalPlays = totalPlays,
            isDemoStats = false
        )
    }

    internal fun computeStreaks(activeDaysSorted: List<Long>, todayEpochDay: Long): Pair<Int, Int> {
        if (activeDaysSorted.isEmpty()) return 0 to 0

        var longest = 1
        var run = 1
        for (i in 1 until activeDaysSorted.size) {
            if (activeDaysSorted[i] == activeDaysSorted[i - 1] + 1L) {
                run++
                if (run > longest) longest = run
            } else if (activeDaysSorted[i] > activeDaysSorted[i - 1] + 1L) {
                run = 1
            }
        }

        val activeSet = activeDaysSorted.toHashSet()
        val anchorDay = when {
            activeSet.contains(todayEpochDay) -> todayEpochDay
            activeSet.contains(todayEpochDay - 1L) -> todayEpochDay - 1L
            else -> return longest to 0
        }

        var current = 0
        var cursor = anchorDay
        while (activeSet.contains(cursor)) {
            current++
            cursor--
        }
        return longest to current
    }

    private fun mergeIntoSittings(
        sortedEvents: List<ListeningEventEntity>,
        maxSessionGapMs: Long
    ): List<ComputedSitting> {
        if (sortedEvents.isEmpty()) return emptyList()
        val result = mutableListOf<ComputedSitting>()

        var startMs = sortedEvents.first().startedAtMs
        var endMs = startMs + sortedEvents.first().durationListenedMs.coerceAtLeast(0L)
        var totalMs = sortedEvents.first().durationListenedMs.coerceAtLeast(0L)
        var count = 1
        var startDay = sortedEvents.first().dayOfWeek

        for (i in 1 until sortedEvents.size) {
            val ev = sortedEvents[i]
            val evDuration = ev.durationListenedMs.coerceAtLeast(0L)
            val evEnd = ev.startedAtMs + evDuration
            val gap = ev.startedAtMs - endMs

            if (gap <= maxSessionGapMs) {
                if (evEnd > endMs) endMs = evEnd
                totalMs += evDuration
                count++
            } else {
                result.add(ComputedSitting(startMs, endMs, totalMs, count, startDay))
                startMs = ev.startedAtMs
                endMs = evEnd
                totalMs = evDuration
                count = 1
                startDay = ev.dayOfWeek
            }
        }
        result.add(ComputedSitting(startMs, endMs, totalMs, count, startDay))
        return result
    }

    internal fun formatPeakTimeWindow(hour: Int): String {
        val h = hour.coerceIn(0, 23)
        val window = when (h) {
            in 5..11 -> "Morning"
            in 12..16 -> "Afternoon"
            in 17..20 -> "Evening"
            else -> "Late Night"
        }
        val hourLabel = when {
            h == 0 -> "12 AM"
            h < 12 -> "$h AM"
            h == 12 -> "12 PM"
            else -> "${h - 12} PM"
        }
        return "$window · $hourLabel"
    }
}
