package dev.platter.vinyl.ui.crates

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.platter.vinyl.model.AlbumCrate
import dev.platter.vinyl.model.PixelStyle
import dev.platter.vinyl.model.Track
import dev.platter.vinyl.model.UserCrate
import dev.platter.vinyl.ui.theme.PixelCornerShape
import dev.platter.vinyl.ui.theme.PixelIcon
import dev.platter.vinyl.ui.theme.PlatterIcon
import dev.platter.vinyl.ui.theme.TurntableArtworkImage
import dev.platter.vinyl.ui.theme.pixelBackdropDither
import dev.platter.vinyl.ui.theme.pixelBevelBorder

@Immutable
data class ArtistCrateEntry(
    val crate: UserCrate,
    val tracks: List<Track>,
    val matchingArtistTrackCount: Int
)

@Immutable
data class ArtistCatalog(
    val artistName: String,
    val tracks: List<Track>,
    val albums: List<AlbumCrate>,
    val matchingCrates: List<ArtistCrateEntry>,
    val coverArtUri: String?,
    val accentColorArgb: Int?,
    val dominantColorArgb: Int?
) {
    val totalDurationMs: Long
        get() = tracks.sumOf { it.durationMs.coerceAtLeast(0L) }
}

/**
 * Pure, unit-testable builder collecting all local tracks, albums/LPs, and user crates
 * belonging to or featuring [artistName] (case-insensitive matching).
 */
internal fun buildArtistCatalog(
    artistName: String,
    allTracks: List<Track>,
    allAlbums: List<AlbumCrate>,
    allUserCrates: List<UserCrate>
): ArtistCatalog {
    val target = artistName.trim()
    val artistTracks = allTracks.filter { it.artist.equals(target, ignoreCase = true) }
    val artistAlbums = allAlbums.filter { album ->
        album.artist.equals(target, ignoreCase = true) ||
            album.tracks.any { it.artist.equals(target, ignoreCase = true) }
    }
    val tracksById = allTracks.associateBy { it.id }
    val artistTrackIds = artistTracks.map { it.id }.toSet()
    val matchingCrates = allUserCrates.mapNotNull { crate ->
        val resolvedTracks = crate.trackIds.mapNotNull { tracksById[it] }
        val matchCount = resolvedTracks.count { it.id in artistTrackIds || it.artist.equals(target, ignoreCase = true) }
        if (matchCount > 0) {
            ArtistCrateEntry(crate = crate, tracks = resolvedTracks, matchingArtistTrackCount = matchCount)
        } else {
            null
        }
    }
    val leadAlbum = artistAlbums.firstOrNull()
    val coverUri = leadAlbum?.displayArtUri ?: artistTracks.firstOrNull()?.displayArtUri
    return ArtistCatalog(
        artistName = target,
        tracks = artistTracks,
        albums = artistAlbums,
        matchingCrates = matchingCrates,
        coverArtUri = coverUri,
        accentColorArgb = leadAlbum?.vibrantColorArgb,
        dominantColorArgb = leadAlbum?.dominantColorArgb
    )
}

/**
 * Fine-grained 32-bit HD pixel `ModalBottomSheet` showcasing an artist's overall catalog,
 * albums/LPs, and playlists/crates featuring that artist — each with **separate `PLAY` and `SHUFFLE` buttons**.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ArtistPlaylistsSheet(
    artistName: String,
    allTracks: List<Track>,
    allAlbums: List<AlbumCrate>,
    allUserCrates: List<UserCrate>,
    currentTrackId: Long?,
    isPlaying: Boolean,
    pixelStyle: PixelStyle,
    onDismiss: () -> Unit,
    onPlayOrdered: (tracks: List<Track>, startIndex: Int) -> Unit,
    onPlayShuffled: (tracks: List<Track>) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val colorScheme = MaterialTheme.colorScheme
    val catalog = remember(artistName, allTracks, allAlbums, allUserCrates) {
        buildArtistCatalog(artistName, allTracks, allAlbums, allUserCrates)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colorScheme.surfaceContainerLow,
        shape = PixelCornerShape(cornerSize = 14.dp, stepSize = 2.dp)
    ) {
        ArtistPlaylistsContent(
            catalog = catalog,
            currentTrackId = currentTrackId,
            isPlaying = isPlaying,
            pixelStyle = pixelStyle,
            onPlayOrdered = { tracks, index ->
                onPlayOrdered(tracks, index)
                onDismiss()
            },
            onPlayShuffled = { tracks ->
                onPlayShuffled(tracks)
                onDismiss()
            },
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 680.dp)
        )
    }
}

/**
 * Scrollable fine-grained pixel content shared by [ArtistPlaylistsSheet] and `ArtistPlaylistsSheetPreview`.
 */
@Composable
internal fun ArtistPlaylistsContent(
    catalog: ArtistCatalog,
    currentTrackId: Long?,
    isPlaying: Boolean,
    pixelStyle: PixelStyle,
    onPlayOrdered: (tracks: List<Track>, startIndex: Int) -> Unit,
    onPlayShuffled: (tracks: List<Track>) -> Unit,
    modifier: Modifier = Modifier
) {
    val colorScheme = MaterialTheme.colorScheme
    val vibrant = catalog.accentColorArgb?.let { Color(it) } ?: colorScheme.primary
    val dominant = catalog.dominantColorArgb?.let { Color(it) } ?: colorScheme.primaryContainer
    var expandedAlbumId by remember { mutableStateOf<Long?>(null) }

    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Artist Hero Header + Separate PLAY / SHUFFLE Buttons
        item(key = "artist_hero", contentType = "artist_hero") {
            val heroShape = remember { PixelCornerShape(cornerSize = 12.dp, stepSize = 2.dp) }
            val portraitShape = remember { PixelCornerShape(cornerSize = 8.dp, stepSize = 2.dp) }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(heroShape)
                    .background(
                        Brush.linearGradient(
                            colors = listOf(
                                dominant.copy(alpha = 0.48f),
                                colorScheme.surfaceContainer
                            )
                        )
                    )
                    .pixelBackdropDither(vibrant, alpha = 0.045f, pixelSize = 2.dp)
                    .pixelBevelBorder(
                        borderColor = vibrant.copy(alpha = 0.55f),
                        highlightColor = Color.White.copy(alpha = 0.22f),
                        shadowColor = Color.Black.copy(alpha = 0.30f),
                        cornerSize = 12.dp,
                        stepSize = 2.dp,
                        borderWidth = 1.5.dp
                    )
                    .padding(16.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(76.dp)
                                .clip(portraitShape)
                                .pixelBevelBorder(
                                    borderColor = Color.White.copy(alpha = 0.28f),
                                    cornerSize = 8.dp,
                                    stepSize = 2.dp,
                                    borderWidth = 1.dp
                                )
                        ) {
                            TurntableArtworkImage(
                                artUri = catalog.coverArtUri,
                                title = catalog.artistName,
                                subtitle = "${catalog.albums.size} LP",
                                seed = catalog.artistName.hashCode().toLong(),
                                pixelStyle = pixelStyle,
                                circularLabel = false,
                                accentColor = vibrant,
                                secondaryColor = dominant,
                                shape = portraitShape,
                                modifier = Modifier.fillMaxSize()
                            )
                        }

                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Text(
                                text = "ARTIST CRATE",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.5.sp),
                                color = colorScheme.primary
                            )
                            Text(
                                text = catalog.artistName,
                                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                                color = colorScheme.onSurface,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${catalog.albums.size} LP${if (catalog.albums.size == 1) "" else "s"} · ${catalog.tracks.size} track${if (catalog.tracks.size == 1) "" else "s"} · ${formatTotalDuration(catalog.totalDurationMs)}",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                                color = colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    // Prominent Separate PLAY and SHUFFLE buttons for the entire artist
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        PixelActionButton(
                            label = "PLAY",
                            icon = PlatterIcon.PLAY,
                            isPrimary = true,
                            enabled = catalog.tracks.isNotEmpty(),
                            onClick = { onPlayOrdered(catalog.tracks, 0) },
                            modifier = Modifier.weight(1f)
                        )
                        PixelActionButton(
                            label = "SHUFFLE",
                            icon = PlatterIcon.SHUFFLE,
                            isPrimary = false,
                            enabled = catalog.tracks.isNotEmpty(),
                            onClick = { onPlayShuffled(catalog.tracks) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        // Artist Albums / LPs
        if (catalog.albums.isNotEmpty()) {
            item(key = "albums_hdr", contentType = "section_hdr") {
                SheetSectionHeader(
                    icon = PlatterIcon.ALBUM,
                    label = "ALBUMS & LPs",
                    count = catalog.albums.size
                )
            }
            items(
                items = catalog.albums,
                key = { "artist_album_${it.albumId}" },
                contentType = { "artist_album_card" }
            ) { album ->
                val expanded = expandedAlbumId == album.albumId
                ArtistAlbumPlaylistCard(
                    album = album,
                    expanded = expanded,
                    currentTrackId = currentTrackId,
                    isPlaying = isPlaying,
                    pixelStyle = pixelStyle,
                    onToggleExpand = {
                        expandedAlbumId = if (expanded) null else album.albumId
                    },
                    onPlayAlbum = { onPlayOrdered(album.tracks, 0) },
                    onShuffleAlbum = { onPlayShuffled(album.tracks) },
                    onPlayTrackIndex = { idx -> onPlayOrdered(album.tracks, idx) }
                )
            }
        }

        // Playlists / User Crates Featuring This Artist
        if (catalog.matchingCrates.isNotEmpty()) {
            item(key = "crates_hdr", contentType = "section_hdr") {
                SheetSectionHeader(
                    icon = PlatterIcon.CRATES,
                    label = "PLAYLISTS & CRATES",
                    count = catalog.matchingCrates.size
                )
            }
            items(
                items = catalog.matchingCrates,
                key = { "artist_crate_${it.crate.id}" },
                contentType = { "artist_crate_card" }
            ) { entry ->
                ArtistCratePlaylistCard(
                    entry = entry,
                    onPlayCrate = { onPlayOrdered(entry.tracks, 0) },
                    onShuffleCrate = { onPlayShuffled(entry.tracks) }
                )
            }
        }

        // All Tracks by Artist
        if (catalog.tracks.isNotEmpty()) {
            item(key = "tracks_hdr", contentType = "section_hdr") {
                SheetSectionHeader(
                    icon = PlatterIcon.TRACK,
                    label = "ALL TRACKS",
                    count = catalog.tracks.size
                )
            }
            itemsIndexed(
                items = catalog.tracks,
                key = { _, track -> "artist_track_${track.id}" },
                contentType = { _, _ -> "artist_track_row" }
            ) { idx, track ->
                val isCurrent = track.id == currentTrackId
                val rowShape = remember { PixelCornerShape(cornerSize = 8.dp, stepSize = 2.dp) }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(rowShape)
                        .background(
                            if (isCurrent) colorScheme.primaryContainer.copy(alpha = 0.52f)
                            else colorScheme.surfaceContainer
                        )
                        .pixelBevelBorder(
                            borderColor = if (isCurrent) colorScheme.primary.copy(alpha = 0.65f)
                            else colorScheme.outlineVariant.copy(alpha = 0.45f),
                            cornerSize = 8.dp,
                            stepSize = 2.dp,
                            borderWidth = 1.dp
                        )
                        .clickable { onPlayOrdered(catalog.tracks, idx) }
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier.width(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        if (isCurrent && isPlaying) {
                            PixelIcon(
                                icon = PlatterIcon.VINYL,
                                contentDescription = "Playing",
                                tint = colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                        } else {
                            Text(
                                text = "${idx + 1}",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 9.5.sp
                                ),
                                color = if (isCurrent) colorScheme.primary else colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                        Text(
                            text = track.title,
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.SemiBold
                            ),
                            color = if (isCurrent) colorScheme.primary else colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${track.album} · ${track.codecLabel}",
                            style = MaterialTheme.typography.bodySmall,
                            color = colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Text(
                        text = formatTimecode(track.durationMs),
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                        color = colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun ArtistAlbumPlaylistCard(
    album: AlbumCrate,
    expanded: Boolean,
    currentTrackId: Long?,
    isPlaying: Boolean,
    pixelStyle: PixelStyle,
    onToggleExpand: () -> Unit,
    onPlayAlbum: () -> Unit,
    onShuffleAlbum: () -> Unit,
    onPlayTrackIndex: (Int) -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    val vibrant = album.vibrantColorArgb?.let { Color(it) } ?: colorScheme.primary
    val dominant = album.dominantColorArgb?.let { Color(it) } ?: colorScheme.primaryContainer
    val cardShape = remember { PixelCornerShape(cornerSize = 10.dp, stepSize = 2.dp) }
    val sleeveShape = remember { PixelCornerShape(cornerSize = 6.dp, stepSize = 2.dp) }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(cardShape)
            .background(colorScheme.surfaceContainer)
            .pixelBevelBorder(
                borderColor = colorScheme.outlineVariant.copy(alpha = 0.65f),
                cornerSize = 10.dp,
                stepSize = 2.dp,
                borderWidth = 1.dp
            )
            .clickable(onClick = onToggleExpand)
            .padding(12.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .width(78.dp)
                        .height(58.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    Box(
                        modifier = Modifier
                            .size(52.dp)
                            .align(Alignment.CenterStart)
                            .graphicsLayer { translationX = 22.dp.toPx() }
                    ) {
                        PeekingVinylDiscCanvas(
                            accentColor = vibrant,
                            baseTint = dominant,
                            rotationDeg = 0f,
                            pixelStyle = pixelStyle,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(58.dp)
                            .align(Alignment.CenterStart)
                            .clip(sleeveShape)
                            .pixelBevelBorder(
                                borderColor = Color.White.copy(alpha = 0.25f),
                                cornerSize = 6.dp,
                                stepSize = 2.dp,
                                borderWidth = 1.dp
                            )
                    ) {
                        PixelAlbumArtwork(
                            artUri = album.displayArtUri,
                            albumId = album.albumId,
                            title = album.title,
                            artist = album.artist,
                            dominantColor = dominant,
                            vibrantColor = vibrant,
                            pixelStyle = pixelStyle,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = album.title,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = buildString {
                            if (album.year > 0) append("${album.year} · ")
                            append("${album.tracks.size} tracks · ")
                            append(formatTotalDuration(album.totalDurationMs))
                        },
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.5.sp),
                        color = colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }

                PixelIcon(
                    icon = if (expanded) PlatterIcon.CHEVRON_DOWN else PlatterIcon.CHEVRON_RIGHT,
                    contentDescription = if (expanded) "Collapse" else "Expand",
                    tint = colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp)
                )
            }

            // Separate compact PLAY and SHUFFLE buttons per LP
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                PixelActionButton(
                    label = "PLAY",
                    icon = PlatterIcon.PLAY,
                    isPrimary = true,
                    compact = true,
                    enabled = album.tracks.isNotEmpty(),
                    onClick = onPlayAlbum,
                    modifier = Modifier.weight(1f)
                )
                PixelActionButton(
                    label = "SHUFFLE",
                    icon = PlatterIcon.SHUFFLE,
                    isPrimary = false,
                    compact = true,
                    enabled = album.tracks.isNotEmpty(),
                    onClick = onShuffleAlbum,
                    modifier = Modifier.weight(1f)
                )
            }

            // Expandable inline LP tracklist
            AnimatedVisibility(visible = expanded) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    album.tracks.forEachIndexed { idx, track ->
                        val isCurr = track.id == currentTrackId
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(PixelCornerShape(6.dp, 2.dp))
                                .background(
                                    if (isCurr) colorScheme.primaryContainer.copy(alpha = 0.5f)
                                    else colorScheme.surfaceContainerLow
                                )
                                .clickable { onPlayTrackIndex(idx) }
                                .padding(horizontal = 10.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "${idx + 1}.",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.5.sp),
                                color = if (isCurr) colorScheme.primary else colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = track.title,
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontWeight = if (isCurr) FontWeight.Bold else FontWeight.Medium
                                ),
                                color = if (isCurr) colorScheme.primary else colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            if (isCurr && isPlaying) {
                                PixelIcon(
                                    icon = PlatterIcon.VINYL,
                                    contentDescription = "Playing",
                                    tint = colorScheme.primary,
                                    modifier = Modifier.size(13.dp)
                                )
                            }
                            Text(
                                text = formatTimecode(track.durationMs),
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.5.sp),
                                color = colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ArtistCratePlaylistCard(
    entry: ArtistCrateEntry,
    onPlayCrate: () -> Unit,
    onShuffleCrate: () -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    val cardShape = remember { PixelCornerShape(cornerSize = 10.dp, stepSize = 2.dp) }
    val badgeShape = remember { PixelCornerShape(cornerSize = 6.dp, stepSize = 2.dp) }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(cardShape)
            .background(colorScheme.surfaceContainer)
            .pixelBevelBorder(
                borderColor = colorScheme.outlineVariant.copy(alpha = 0.6f),
                cornerSize = 10.dp,
                stepSize = 2.dp,
                borderWidth = 1.dp
            )
            .padding(12.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(badgeShape)
                        .background(colorScheme.secondaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    PixelIcon(
                        icon = PlatterIcon.CRATES,
                        contentDescription = null,
                        tint = colorScheme.onSecondaryContainer,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                    Text(
                        text = entry.crate.name,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${entry.matchingArtistTrackCount} by artist · ${entry.tracks.size} total tracks",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.5.sp),
                        color = colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                PixelActionButton(
                    label = "PLAY",
                    icon = PlatterIcon.PLAY,
                    isPrimary = true,
                    compact = true,
                    enabled = entry.tracks.isNotEmpty(),
                    onClick = onPlayCrate,
                    modifier = Modifier.weight(1f)
                )
                PixelActionButton(
                    label = "SHUFFLE",
                    icon = PlatterIcon.SHUFFLE,
                    isPrimary = false,
                    compact = true,
                    enabled = entry.tracks.isNotEmpty(),
                    onClick = onShuffleCrate,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun PixelActionButton(
    label: String,
    icon: PlatterIcon,
    isPrimary: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
    enabled: Boolean = true
) {
    val colorScheme = MaterialTheme.colorScheme
    val shape = remember { PixelCornerShape(cornerSize = 6.dp, stepSize = 2.dp) }
    val bg = if (isPrimary) colorScheme.primary else colorScheme.secondaryContainer
    val fg = if (isPrimary) colorScheme.onPrimary else colorScheme.onSecondaryContainer
    val border = if (isPrimary) colorScheme.primary else colorScheme.outlineVariant.copy(alpha = 0.7f)

    Box(
        modifier = modifier
            .clip(shape)
            .background(if (enabled) bg else colorScheme.surfaceContainerHighest)
            .pixelBevelBorder(
                borderColor = if (enabled) border else colorScheme.outlineVariant.copy(alpha = 0.4f),
                highlightColor = Color.White.copy(alpha = if (isPrimary) 0.25f else 0.14f),
                shadowColor = Color.Black.copy(alpha = 0.26f),
                cornerSize = 6.dp,
                stepSize = 2.dp,
                borderWidth = 1.dp
            )
            .clickable(enabled = enabled, onClick = onClick)
            .padding(vertical = if (compact) 8.dp else 12.dp, horizontal = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            PixelIcon(
                icon = icon,
                contentDescription = label,
                tint = if (enabled) fg else colorScheme.onSurfaceVariant,
                modifier = Modifier.size(if (compact) 14.dp else 16.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = if (compact) 9.sp else 10.sp,
                    fontWeight = FontWeight.Bold
                ),
                color = if (enabled) fg else colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun SheetSectionHeader(
    icon: PlatterIcon,
    label: String,
    count: Int
) {
    val colorScheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        PixelIcon(
            icon = icon,
            contentDescription = null,
            tint = colorScheme.primary,
            modifier = Modifier.size(14.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 9.5.sp,
                fontWeight = FontWeight.Bold
            ),
            color = colorScheme.onSurface
        )
        Spacer(modifier = Modifier.weight(1f))
        Text(
            text = "$count",
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
            color = colorScheme.primary
        )
    }
}
