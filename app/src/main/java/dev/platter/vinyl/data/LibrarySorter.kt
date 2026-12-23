package dev.platter.vinyl.data

import dev.platter.vinyl.model.AlbumCrate
import dev.platter.vinyl.model.ArtistCrate
import dev.platter.vinyl.model.FolderCrate
import dev.platter.vinyl.model.SortCriterion
import dev.platter.vinyl.model.SortDirection
import dev.platter.vinyl.model.SortOption
import dev.platter.vinyl.model.Track
import dev.platter.vinyl.model.UserCrate
import java.util.Locale

/**
 * Pure Kotlin sorter supporting all 9 [SortCriterion] × 2 [SortDirection] combinations across
 * tracks, albums, artists, folders, and custom user crates.
 */
object LibrarySorter {

    fun sortTracks(tracks: List<Track>, option: SortOption): List<Track> {
        if (tracks.size <= 1) return tracks
        val comparator: Comparator<Track> = when (option.criterion) {
            SortCriterion.DATE_ADDED -> compareBy<Track> { it.dateAddedSec }.thenBy { it.id }
            SortCriterion.DURATION -> compareBy<Track> { it.durationMs }.thenBy { it.title.lowercase(Locale.ROOT) }
            SortCriterion.TITLE -> compareBy<Track> { it.title.lowercase(Locale.ROOT) }.thenBy { it.artist.lowercase(Locale.ROOT) }
            SortCriterion.ARTIST -> compareBy<Track> { it.artist.lowercase(Locale.ROOT) }
                .thenBy { it.album.lowercase(Locale.ROOT) }
                .thenBy { it.discNumber }
                .thenBy { it.trackNumber }
            SortCriterion.ALBUM -> compareBy<Track> { it.album.lowercase(Locale.ROOT) }
                .thenBy { it.discNumber }
                .thenBy { it.trackNumber }
            SortCriterion.RELEASE_YEAR -> compareBy<Track> { it.year }.thenBy { it.title.lowercase(Locale.ROOT) }
            SortCriterion.MOST_PLAYED -> compareBy<Track> { it.playCount }.thenBy { it.dateAddedSec }
            SortCriterion.BITRATE -> compareBy<Track> { it.bitrateKbps }
                .thenBy { it.sampleRateHz }
                .thenBy { it.bitDepth }
            SortCriterion.FILE_SIZE -> compareBy<Track> { it.fileSizeBytes }.thenBy { it.title.lowercase(Locale.ROOT) }
        }
        return tracks.sortedWith(if (option.direction == SortDirection.DESCENDING) comparator.reversed() else comparator)
    }

    fun sortAlbums(albums: List<AlbumCrate>, option: SortOption): List<AlbumCrate> {
        if (albums.size <= 1) return albums
        val comparator: Comparator<AlbumCrate> = when (option.criterion) {
            SortCriterion.DATE_ADDED -> compareBy<AlbumCrate> { album ->
                album.tracks.maxOfOrNull { it.dateAddedSec } ?: 0L
            }.thenBy { it.title.lowercase(Locale.ROOT) }
            SortCriterion.DURATION -> compareBy<AlbumCrate> { it.totalDurationMs }
                .thenBy { it.title.lowercase(Locale.ROOT) }
            SortCriterion.TITLE, SortCriterion.ALBUM -> compareBy<AlbumCrate> { it.title.lowercase(Locale.ROOT) }
                .thenBy { it.artist.lowercase(Locale.ROOT) }
            SortCriterion.ARTIST -> compareBy<AlbumCrate> { it.artist.lowercase(Locale.ROOT) }
                .thenBy { it.title.lowercase(Locale.ROOT) }
            SortCriterion.RELEASE_YEAR -> compareBy<AlbumCrate> { it.year }
                .thenBy { it.title.lowercase(Locale.ROOT) }
            SortCriterion.MOST_PLAYED -> compareBy<AlbumCrate> { album ->
                album.tracks.sumOf { it.playCount }
            }.thenBy { it.title.lowercase(Locale.ROOT) }
            SortCriterion.BITRATE -> compareBy<AlbumCrate> { album ->
                album.tracks.maxOfOrNull { it.bitrateKbps } ?: 0
            }.thenBy { album -> album.tracks.maxOfOrNull { it.sampleRateHz } ?: 0 }
            SortCriterion.FILE_SIZE -> compareBy<AlbumCrate> { album ->
                album.tracks.sumOf { it.fileSizeBytes }
            }.thenBy { it.title.lowercase(Locale.ROOT) }
        }
        return albums.sortedWith(if (option.direction == SortDirection.DESCENDING) comparator.reversed() else comparator)
    }

    fun sortArtists(artists: List<ArtistCrate>, option: SortOption): List<ArtistCrate> {
        if (artists.size <= 1) return artists
        val comparator: Comparator<ArtistCrate> = when (option.criterion) {
            SortCriterion.DATE_ADDED -> compareBy<ArtistCrate> { artist ->
                artist.tracks.maxOfOrNull { it.dateAddedSec } ?: 0L
            }.thenBy { it.name.lowercase(Locale.ROOT) }
            SortCriterion.DURATION -> compareBy<ArtistCrate> { artist ->
                artist.tracks.sumOf { it.durationMs }
            }.thenBy { it.name.lowercase(Locale.ROOT) }
            SortCriterion.TITLE, SortCriterion.ARTIST, SortCriterion.ALBUM ->
                compareBy<ArtistCrate> { it.name.lowercase(Locale.ROOT) }
            SortCriterion.RELEASE_YEAR -> compareBy<ArtistCrate> { artist ->
                artist.tracks.maxOfOrNull { it.year } ?: 0
            }.thenBy { it.name.lowercase(Locale.ROOT) }
            SortCriterion.MOST_PLAYED -> compareBy<ArtistCrate> { artist ->
                artist.tracks.sumOf { it.playCount }
            }.thenBy { it.name.lowercase(Locale.ROOT) }
            SortCriterion.BITRATE -> compareBy<ArtistCrate> { artist ->
                artist.tracks.maxOfOrNull { it.bitrateKbps } ?: 0
            }.thenBy { it.name.lowercase(Locale.ROOT) }
            SortCriterion.FILE_SIZE -> compareBy<ArtistCrate> { artist ->
                artist.tracks.sumOf { it.fileSizeBytes }
            }.thenBy { it.name.lowercase(Locale.ROOT) }
        }
        return artists.sortedWith(if (option.direction == SortDirection.DESCENDING) comparator.reversed() else comparator)
    }

    fun sortFolders(folders: List<FolderCrate>, option: SortOption): List<FolderCrate> {
        if (folders.size <= 1) return folders
        val comparator: Comparator<FolderCrate> = when (option.criterion) {
            SortCriterion.DATE_ADDED -> compareBy<FolderCrate> { folder ->
                folder.tracks.maxOfOrNull { it.dateAddedSec } ?: 0L
            }.thenBy { it.displayName.lowercase(Locale.ROOT) }
            SortCriterion.DURATION -> compareBy<FolderCrate> { folder ->
                folder.tracks.sumOf { it.durationMs }
            }.thenBy { it.displayName.lowercase(Locale.ROOT) }
            SortCriterion.TITLE, SortCriterion.ARTIST, SortCriterion.ALBUM ->
                compareBy<FolderCrate> { it.displayName.lowercase(Locale.ROOT) }
            SortCriterion.RELEASE_YEAR -> compareBy<FolderCrate> { folder ->
                folder.tracks.maxOfOrNull { it.year } ?: 0
            }.thenBy { it.displayName.lowercase(Locale.ROOT) }
            SortCriterion.MOST_PLAYED -> compareBy<FolderCrate> { folder ->
                folder.tracks.sumOf { it.playCount }
            }.thenBy { it.displayName.lowercase(Locale.ROOT) }
            SortCriterion.BITRATE -> compareBy<FolderCrate> { folder ->
                folder.tracks.maxOfOrNull { it.bitrateKbps } ?: 0
            }.thenBy { it.displayName.lowercase(Locale.ROOT) }
            SortCriterion.FILE_SIZE -> compareBy<FolderCrate> { folder ->
                folder.tracks.sumOf { it.fileSizeBytes }
            }.thenBy { it.displayName.lowercase(Locale.ROOT) }
        }
        return folders.sortedWith(if (option.direction == SortDirection.DESCENDING) comparator.reversed() else comparator)
    }

    fun sortUserCrates(
        crates: List<UserCrate>,
        trackMap: Map<Long, Track>,
        option: SortOption
    ): List<UserCrate> {
        if (crates.size <= 1) return crates
        val comparator: Comparator<UserCrate> = when (option.criterion) {
            SortCriterion.DATE_ADDED -> compareBy<UserCrate> { it.createdAtMs }
                .thenBy { it.name.lowercase(Locale.ROOT) }
            SortCriterion.DURATION -> compareBy<UserCrate> { crate ->
                crate.trackIds.sumOf { trackMap[it]?.durationMs ?: 0L }
            }.thenBy { it.name.lowercase(Locale.ROOT) }
            SortCriterion.TITLE, SortCriterion.ARTIST, SortCriterion.ALBUM ->
                compareBy<UserCrate> { it.name.lowercase(Locale.ROOT) }
            SortCriterion.RELEASE_YEAR -> compareBy<UserCrate> { crate ->
                crate.trackIds.maxOfOrNull { trackMap[it]?.year ?: 0 } ?: 0
            }.thenBy { it.name.lowercase(Locale.ROOT) }
            SortCriterion.MOST_PLAYED -> compareBy<UserCrate> { crate ->
                crate.trackIds.sumOf { trackMap[it]?.playCount ?: 0 }
            }.thenBy { it.name.lowercase(Locale.ROOT) }
            SortCriterion.BITRATE -> compareBy<UserCrate> { crate ->
                crate.trackIds.maxOfOrNull { trackMap[it]?.bitrateKbps ?: 0 } ?: 0
            }.thenBy { it.name.lowercase(Locale.ROOT) }
            SortCriterion.FILE_SIZE -> compareBy<UserCrate> { crate ->
                crate.trackIds.sumOf { trackMap[it]?.fileSizeBytes ?: 0L }
            }.thenBy { it.name.lowercase(Locale.ROOT) }
        }
        return crates.sortedWith(if (option.direction == SortDirection.DESCENDING) comparator.reversed() else comparator)
    }
}
