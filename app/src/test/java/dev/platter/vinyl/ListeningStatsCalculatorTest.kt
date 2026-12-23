package dev.platter.vinyl

import dev.platter.vinyl.data.ListeningEventEntity
import dev.platter.vinyl.data.ListeningStatsCalculator
import dev.platter.vinyl.model.AlbumCrate
import dev.platter.vinyl.model.Track
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneOffset

class ListeningStatsCalculatorTest {

    private val zone = ZoneOffset.UTC
    private val baseDate = LocalDate.of(2026, 12, 23) // Wednesday

    private fun eventAt(
        id: Long,
        dateTime: LocalDateTime,
        durationMs: Long,
        trackId: Long,
        title: String,
        artist: String,
        album: String = "LP",
        genre: String = "Jazz"
    ): ListeningEventEntity {
        val instant = dateTime.toInstant(zone)
        return ListeningEventEntity(
            id = id,
            trackId = trackId,
            title = title,
            artist = artist,
            album = album,
            genre = genre,
            startedAtMs = instant.toEpochMilli(),
            durationListenedMs = durationMs,
            dayOfWeek = dateTime.dayOfWeek.value,
            hourOfDay = dateTime.hour,
            epochDay = dateTime.toLocalDate().toEpochDay()
        )
    }

    @Test
    fun compute_emptyEvents_returnsZeroedBreakdowns() {
        val stats = ListeningStatsCalculator.compute(
            events = emptyList(),
            nowMs = baseDate.atTime(12, 0).toInstant(zone).toEpochMilli(),
            zoneId = zone
        )
        assertEquals(0L, stats.totalListenMs)
        assertEquals(0L, stats.todayListenMs)
        assertEquals(0, stats.longestStreakDays)
        assertEquals(0, stats.currentStreakDays)
        assertEquals(7, stats.dayOfWeekBreakdown.size)
        assertEquals(24, stats.hourOfDayBreakdown.size)
        assertEquals("—", stats.peakDayLabel)
        assertEquals("—", stats.peakTimeWindowLabel)
        assertFalse(stats.isDemoStats)
    }

    @Test
    fun compute_aggregatesTotalsStreaksSittingsPeaksAndRankings() {
        val sat = LocalDate.of(2026, 12, 19) // Saturday (6)
        val sun = LocalDate.of(2026, 12, 20) // Sunday (7)
        val tue = LocalDate.of(2026, 12, 22) // Tuesday (2)
        val wed = baseDate                   // Wednesday (3) = today

        val nowMs = wed.atTime(23, 0).toInstant(zone).toEpochMilli()
        val recentAddedSec = (nowMs / 1000L) - 86_400L // 1 day ago (within 30d window)

        val tracksById = mapOf(
            1L to Track(1L, "Sunlit Needle", "Harbor & Reed", "Amber Horizons", 10L, 240_000L, 1, contentUri = "c://1", genre = "Jazz", dateAddedSec = recentAddedSec, isFavorite = true),
            2L to Track(2L, "Cobalt Avenue", "Nora Halvorsen", "Midnight Pressing", 20L, 300_000L, 1, contentUri = "c://2", genre = "Ambient", dateAddedSec = recentAddedSec - 60L * 86_400L),
            3L to Track(3L, "Moss & Reel", "Koji Takahashi", "Botanical Tapes", 30L, 180_000L, 1, contentUri = "c://3", genre = "Jazz", dateAddedSec = recentAddedSec)
        )
        val albumsById = mapOf(
            10L to AlbumCrate(10L, "Amber Horizons", "Harbor & Reed", vibrantColorArgb = 0xFFD97228.toInt()),
            20L to AlbumCrate(20L, "Midnight Pressing", "Nora Halvorsen", vibrantColorArgb = 0xFF4A78D0.toInt())
        )

        val events = listOf(
            // Saturday sitting of 3 consecutive tracks (gap <= 15m -> merged into ONE sitting = 18 min total)
            eventAt(1L, sat.atTime(22, 0), 360_000L, 1L, "Sunlit Needle", "Harbor & Reed", genre = "Jazz"),
            eventAt(2L, sat.atTime(22, 10), 420_000L, 2L, "Cobalt Avenue", "Nora Halvorsen", genre = "Ambient"),
            eventAt(3L, sat.atTime(22, 22), 300_000L, 1L, "Sunlit Needle", "Harbor & Reed", genre = "Jazz"),
            // Gap of 28 minutes (> 15m) splits into a second Saturday sitting (4 min)
            eventAt(4L, sat.atTime(23, 0), 240_000L, 3L, "Moss & Reel", "Koji Takahashi", genre = "Jazz"),
            // Sunday (consecutive to Saturday -> 2-day run)
            eventAt(5L, sun.atTime(14, 0), 300_000L, 2L, "Cobalt Avenue", "Nora Halvorsen", genre = "Ambient"),
            // Tuesday + Wednesday (today) -> 2-day current streak; total active days = 4
            eventAt(6L, tue.atTime(22, 15), 240_000L, 1L, "Sunlit Needle", "Harbor & Reed", genre = "Jazz"),
            eventAt(7L, wed.atTime(22, 30), 300_000L, 3L, "Moss & Reel", "Koji Takahashi", genre = "Jazz")
        )

        val stats = ListeningStatsCalculator.compute(
            events = events,
            tracksById = tracksById,
            albumsById = albumsById,
            favoriteIds = setOf(1L),
            nowMs = nowMs,
            zoneId = zone
        )

        val expectedTotal = 360_000L + 420_000L + 300_000L + 240_000L + 300_000L + 240_000L + 300_000L
        assertEquals(expectedTotal, stats.totalListenMs)
        assertEquals(7, stats.totalPlays)
        assertEquals(300_000L, stats.todayListenMs)
        assertEquals(expectedTotal / 4L, stats.dailyAverageMs)

        assertEquals(2, stats.longestStreakDays)
        assertEquals(2, stats.currentStreakDays)

        // Longest sitting merged the 3 Saturday 22:xx tracks (1,080,000 ms)
        assertEquals(1_080_000L, stats.longestSittingMs)
        assertEquals(3, stats.longestSittingTrackCount)
        assertEquals(sat.atTime(22, 0).toInstant(zone).toEpochMilli(), stats.longestSittingDateMs)

        assertEquals("Saturday", stats.peakDayLabel)
        assertEquals(1_320_000L, stats.peakDayListenMs)
        assertEquals(22, stats.peakHour)
        assertEquals("Late Night · 10 PM", stats.peakTimeWindowLabel)

        // Top song is Sunlit Needle (900,000 ms, 3 plays)
        assertEquals("Sunlit Needle", stats.topSongs.first().track.title)
        assertEquals(3, stats.topSongs.first().playCount)
        assertEquals(900_000L, stats.topSongs.first().totalListenMs)

        // Top genre is Jazz (1,440,000 ms) vs Ambient (720,000 ms) -> ~66.7% / ~33.3%
        assertEquals("Jazz", stats.topGenres.first().genre)
        val totalShare = stats.topGenres.sumOf { it.sharePercent.toDouble() }
        assertTrue("Expected genre share sum ~100%, got $totalShare", totalShare in 99.8..100.2)

        // Favorite artist #1 is Harbor & Reed with album vibrant seed preserved
        assertEquals("Harbor & Reed", stats.favoriteArtists.first().artist)
        assertEquals(0xFFD97228.toInt(), stats.favoriteArtists.first().seedColorArgb)

        // New favorites include recent/favorited tracks (1 & 3), excluding older non-favorited track 2
        val newFavIds = stats.newFavoriteSongs.map { it.track.id }
        assertTrue(1L in newFavIds && 3L in newFavIds)
        assertFalse(2L in newFavIds)
    }

    @Test
    fun computeStreaks_andPeakTimeWindowFormatting() {
        val today = 20_000L
        // Longest run 4 days (19990..19993), active yesterday (19999) + 19998 -> current = 2
        val (longest, current) = ListeningStatsCalculator.computeStreaks(
            activeDaysSorted = listOf(19990L, 19991L, 19992L, 19993L, 19998L, 19999L),
            todayEpochDay = today
        )
        assertEquals(4, longest)
        assertEquals(2, current)

        // Broken streak (>1 day ago)
        val (l2, c2) = ListeningStatsCalculator.computeStreaks(
            activeDaysSorted = listOf(19990L, 19991L),
            todayEpochDay = today
        )
        assertEquals(2, l2)
        assertEquals(0, c2)

        assertEquals("Late Night · 12 AM", ListeningStatsCalculator.formatPeakTimeWindow(0))
        assertEquals("Morning · 8 AM", ListeningStatsCalculator.formatPeakTimeWindow(8))
        assertEquals("Afternoon · 12 PM", ListeningStatsCalculator.formatPeakTimeWindow(12))
        assertEquals("Evening · 6 PM", ListeningStatsCalculator.formatPeakTimeWindow(18))
        assertEquals("Late Night · 11 PM", ListeningStatsCalculator.formatPeakTimeWindow(23))
    }
}
