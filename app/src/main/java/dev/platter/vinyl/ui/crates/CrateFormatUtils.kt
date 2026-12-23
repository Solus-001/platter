package dev.platter.vinyl.ui.crates

import dev.platter.vinyl.model.AlbumCrate
import dev.platter.vinyl.model.ArtistCrate
import dev.platter.vinyl.model.FolderCrate
import dev.platter.vinyl.model.Track
import java.util.Locale

internal fun formatTimecode(ms: Long): String {
    val totalSeconds = (ms.coerceAtLeast(0L)) / 1000L
    val minutes = totalSeconds / 60L
    val seconds = totalSeconds % 60L
    return String.format(Locale.ROOT, "%d:%02d", minutes, seconds)
}

internal fun formatTotalDuration(ms: Long): String {
    val totalMinutes = (ms.coerceAtLeast(0L)) / 60_000L
    val hours = totalMinutes / 60L
    val minutes = totalMinutes % 60L
    return if (hours > 0L) {
        "${hours}h ${minutes}m"
    } else {
        "${minutes} min"
    }
}

internal fun formatCountdown(ms: Long): String {
    val totalSeconds = (ms.coerceAtLeast(0L)) / 1000L
    val minutes = totalSeconds / 60L
    val seconds = totalSeconds % 60L
    return String.format(Locale.ROOT, "%02d:%02d", minutes, seconds)
}

internal fun filterAlbums(albums: List<AlbumCrate>, query: String): List<AlbumCrate> {
    val q = query.trim().lowercase(Locale.ROOT)
    if (q.isEmpty()) return albums
    return albums.filter { album ->
        album.title.lowercase(Locale.ROOT).contains(q) ||
            album.artist.lowercase(Locale.ROOT).contains(q) ||
            album.year.toString().contains(q) ||
            album.tracks.any { it.title.lowercase(Locale.ROOT).contains(q) }
    }
}

internal fun filterTracks(tracks: List<Track>, query: String): List<Track> {
    val q = query.trim().lowercase(Locale.ROOT)
    if (q.isEmpty()) return tracks
    return tracks.filter { track ->
        track.title.lowercase(Locale.ROOT).contains(q) ||
            track.artist.lowercase(Locale.ROOT).contains(q) ||
            track.album.lowercase(Locale.ROOT).contains(q) ||
            track.folderName.lowercase(Locale.ROOT).contains(q) ||
            track.codecLabel.lowercase(Locale.ROOT).contains(q)
    }
}

internal fun filterArtists(artists: List<ArtistCrate>, query: String): List<ArtistCrate> {
    val q = query.trim().lowercase(Locale.ROOT)
    if (q.isEmpty()) return artists
    return artists.filter { artist ->
        artist.name.lowercase(Locale.ROOT).contains(q) ||
            artist.tracks.any {
                it.album.lowercase(Locale.ROOT).contains(q) ||
                    it.title.lowercase(Locale.ROOT).contains(q)
            }
    }
}

internal fun filterFolders(folders: List<FolderCrate>, query: String): List<FolderCrate> {
    val q = query.trim().lowercase(Locale.ROOT)
    if (q.isEmpty()) return folders
    return folders.filter { folder ->
        folder.displayName.lowercase(Locale.ROOT).contains(q) ||
            folder.path.lowercase(Locale.ROOT).contains(q) ||
            folder.tracks.any { it.title.lowercase(Locale.ROOT).contains(q) }
    }
}
