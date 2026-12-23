package dev.platter.vinyl

import dev.platter.vinyl.data.LibrarySorter
import dev.platter.vinyl.model.AlbumCrate
import dev.platter.vinyl.model.ArtistCrate
import dev.platter.vinyl.model.FolderCrate
import dev.platter.vinyl.model.SortCriterion
import dev.platter.vinyl.model.SortDirection
import dev.platter.vinyl.model.SortOption
import dev.platter.vinyl.model.Track
import dev.platter.vinyl.model.UserCrate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LibrarySorterTest {

    private val t1 = Track(
        id = 1L,
        title = "Cedar",
        artist = "Zora",
        album = "Boreal",
        albumId = 10L,
        durationMs = 180_000L,
        trackNumber = 2,
        year = 2019,
        contentUri = "content://media/1",
        dateAddedSec = 1000L,
        bitrateKbps = 320,
        sampleRateHz = 44100,
        bitDepth = 16,
        fileSizeBytes = 7_000_000L,
        playCount = 12,
        genre = "Jazz"
    )
    private val t2 = Track(
        id = 2L,
        title = "Amber",
        artist = "Maren",
        album = "Solstice",
        albumId = 20L,
        durationMs = 300_000L,
        trackNumber = 1,
        year = 2025,
        contentUri = "content://media/2",
        dateAddedSec = 3000L,
        bitrateKbps = 2100,
        sampleRateHz = 96000,
        bitDepth = 24,
        fileSizeBytes = 65_000_000L,
        playCount = 4,
        genre = "Ambient"
    )
    private val t3 = Track(
        id = 3L,
        title = "Birch",
        artist = "Atelier",
        album = "Aurora",
        albumId = 30L,
        durationMs = 120_000L,
        trackNumber = 3,
        year = 2022,
        contentUri = "content://media/3",
        dateAddedSec = 2000L,
        bitrateKbps = 1411,
        sampleRateHz = 44100,
        bitDepth = 16,
        fileSizeBytes = 22_000_000L,
        playCount = 25,
        genre = "Electronic"
    )
    private val tracks = listOf(t1, t2, t3)

    @Test
    fun sortTracks_allNineCriteria_bothDirections() {
        val expectedDesc = mapOf(
            SortCriterion.DATE_ADDED to listOf(2L, 3L, 1L),   // Newest first
            SortCriterion.DURATION to listOf(2L, 1L, 3L),     // Longest first
            SortCriterion.TITLE to listOf(1L, 3L, 2L),        // Z -> A
            SortCriterion.ARTIST to listOf(1L, 2L, 3L),       // Z -> A
            SortCriterion.ALBUM to listOf(2L, 1L, 3L),        // Z -> A
            SortCriterion.RELEASE_YEAR to listOf(2L, 3L, 1L), // Newest first
            SortCriterion.MOST_PLAYED to listOf(3L, 1L, 2L),  // Most played first
            SortCriterion.BITRATE to listOf(2L, 3L, 1L),      // Highest first
            SortCriterion.FILE_SIZE to listOf(2L, 3L, 1L)     // Largest first
        )

        assertEquals(SortCriterion.entries.size, expectedDesc.size)

        expectedDesc.forEach { (criterion, descIds) ->
            val desc = LibrarySorter.sortTracks(tracks, SortOption(criterion, SortDirection.DESCENDING))
            assertEquals("DESC failed for $criterion", descIds, desc.map { it.id })

            val asc = LibrarySorter.sortTracks(tracks, SortOption(criterion, SortDirection.ASCENDING))
            assertEquals("ASC failed for $criterion", descIds.reversed(), asc.map { it.id })
        }
    }

    @Test
    fun sortAlbums_artists_folders_andUserCrates() {
        val albums = listOf(
            AlbumCrate(10L, "Boreal", "Zora", year = 2019, tracks = listOf(t1)),
            AlbumCrate(20L, "Solstice", "Maren", year = 2025, tracks = listOf(t2)),
            AlbumCrate(30L, "Aurora", "Atelier", year = 2022, tracks = listOf(t3))
        )
        assertEquals(
            listOf(20L, 30L, 10L),
            LibrarySorter.sortAlbums(albums, SortOption(SortCriterion.DATE_ADDED, SortDirection.DESCENDING)).map { it.albumId }
        )
        assertEquals(
            listOf(30L, 10L, 20L),
            LibrarySorter.sortAlbums(albums, SortOption(SortCriterion.MOST_PLAYED, SortDirection.DESCENDING)).map { it.albumId }
        )
        assertEquals(
            listOf(30L, 10L, 20L),
            LibrarySorter.sortAlbums(albums, SortOption(SortCriterion.DURATION, SortDirection.ASCENDING)).map { it.albumId }
        )

        val artists = listOf(
            ArtistCrate("Zora", 1, 1, tracks = listOf(t1)),
            ArtistCrate("Maren", 1, 1, tracks = listOf(t2)),
            ArtistCrate("Atelier", 1, 1, tracks = listOf(t3))
        )
        assertEquals(
            listOf("Atelier", "Maren", "Zora"),
            LibrarySorter.sortArtists(artists, SortOption(SortCriterion.ARTIST, SortDirection.ASCENDING)).map { it.name }
        )

        val folders = listOf(
            FolderCrate("/a", "Jazz LP", 1, tracks = listOf(t1)),
            FolderCrate("/b", "Ambient LP", 1, tracks = listOf(t2)),
            FolderCrate("/c", "Dub LP", 1, tracks = listOf(t3))
        )
        assertEquals(
            listOf("Ambient LP", "Dub LP", "Jazz LP"),
            LibrarySorter.sortFolders(folders, SortOption(SortCriterion.FILE_SIZE, SortDirection.DESCENDING)).map { it.displayName }
        )

        val trackMap = tracks.associateBy { it.id }
        val crates = listOf(
            UserCrate(1L, "Old Mix", trackIds = listOf(1L), createdAtMs = 100L),
            UserCrate(2L, "New Mix", trackIds = listOf(2L), createdAtMs = 500L),
            UserCrate(3L, "Big Mix", trackIds = listOf(1L, 2L, 3L), createdAtMs = 300L)
        )
        assertEquals(
            listOf(2L, 3L, 1L),
            LibrarySorter.sortUserCrates(crates, trackMap, SortOption(SortCriterion.DATE_ADDED, SortDirection.DESCENDING)).map { it.id }
        )
        assertEquals(
            listOf(3L, 2L, 1L),
            LibrarySorter.sortUserCrates(crates, trackMap, SortOption(SortCriterion.DURATION, SortDirection.DESCENDING)).map { it.id }
        )
        assertTrue(LibrarySorter.sortTracks(emptyList(), SortOption()).isEmpty())
    }
}
