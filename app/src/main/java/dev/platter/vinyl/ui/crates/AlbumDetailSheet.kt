package dev.platter.vinyl.ui.crates

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.ImageSearch
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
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
import dev.platter.vinyl.ui.theme.HiResBadge
import dev.platter.vinyl.ui.theme.PixelCornerShape
import dev.platter.vinyl.ui.theme.PixelIcon
import dev.platter.vinyl.ui.theme.PlatterIcon
import dev.platter.vinyl.ui.theme.pixelBevelBorder

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AlbumDetailSheet(
    album: AlbumCrate,
    currentTrackId: Long?,
    isPlaying: Boolean,
    favoriteTrackIds: Set<Long>,
    pixelStyle: PixelStyle,
    showAudioBadges: Boolean,
    onDismiss: () -> Unit,
    onPlayTrackIndex: (startIndex: Int) -> Unit,
    onShufflePlay: () -> Unit,
    onToggleFavorite: (trackId: Long) -> Unit,
    onAddToCrate: (track: Track) -> Unit,
    onFetchAlbumArt: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val colorScheme = MaterialTheme.colorScheme
    val vibrant = album.vibrantColorArgb?.let { Color(it) } ?: colorScheme.primary
    val dominant = album.dominantColorArgb?.let { Color(it) } ?: colorScheme.primaryContainer
    val leadTrack = album.tracks.firstOrNull()
    val sideA = album.sideATracks
    val sideB = album.sideBTracks

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp)
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Album Sleeve + Peeking Vinyl Hero Header
            item(key = "album_hero") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(24.dp))
                        .background(
                            Brush.linearGradient(
                                colors = listOf(
                                    dominant.copy(alpha = 0.40f),
                                    colorScheme.surfaceContainer
                                )
                            )
                        )
                        .padding(16.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .width(142.dp)
                                .height(106.dp),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(96.dp)
                                    .align(Alignment.CenterStart)
                                    .graphicsLayer { translationX = 42.dp.toPx() }
                            ) {
                                PeekingVinylDiscCanvas(
                                    accentColor = vibrant,
                                    baseTint = dominant,
                                    rotationDeg = if (isPlaying) 32f else 0f,
                                    pixelStyle = pixelStyle,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .size(106.dp)
                                    .align(Alignment.CenterStart)
                                    .shadow(8.dp, RoundedCornerShape(14.dp))
                                    .clip(RoundedCornerShape(14.dp))
                                    .border(1.dp, Color.White.copy(alpha = 0.2f), RoundedCornerShape(14.dp))
                            ) {
                                PixelAlbumArtwork(
                                    artUri = album.displayArtUri,
                                    albumId = album.albumId,
                                    title = album.title,
                                    artist = album.artist,
                                    dominantColor = dominant,
                                    vibrantColor = vibrant,
                                    pixelStyle = pixelStyle,
                                    modifier = Modifier.fillMaxWidth().height(106.dp)
                                )
                            }
                        }

                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Text(
                                text = album.title,
                                style = MaterialTheme.typography.titleLarge.copy(
                                    fontWeight = FontWeight.ExtraBold,
                                    letterSpacing = (-0.5).sp
                                ),
                                color = colorScheme.onSurface,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = album.artist,
                                style = MaterialTheme.typography.bodyMedium,
                                color = colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = buildString {
                                    if (album.year > 0) append("${album.year} · ")
                                    append("${album.tracks.size} tracks · ")
                                    append(formatTotalDuration(album.totalDurationMs))
                                },
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFeatureSettings = "tnum"
                                ),
                                color = colorScheme.onSurfaceVariant.copy(alpha = 0.85f)
                            )
                            if (showAudioBadges && leadTrack != null) {
                                HiResBadge(track = leadTrack)
                            }
                        }
                    }
                }
            }

            // Action pills: Play / Shuffle / Cover lookup
            item(key = "album_actions") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = {
                            onPlayTrackIndex(0)
                            onDismiss()
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp),
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colorScheme.primary,
                            contentColor = colorScheme.onPrimary
                        )
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = null,
                            modifier = Modifier.size(19.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Play LP", fontWeight = FontWeight.SemiBold)
                    }

                    FilledTonalButton(
                        onClick = {
                            onShufflePlay()
                            onDismiss()
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Shuffle,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Shuffle", fontWeight = FontWeight.Medium)
                    }

                    if (album.displayArtUri == null) {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = colorScheme.surfaceContainerHighest,
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .clickable(onClick = onFetchAlbumArt)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.ImageSearch,
                                    contentDescription = "Find cover art",
                                    tint = colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            }

            // SIDE A header & tracks
            if (sideA.isNotEmpty()) {
                item(key = "side_a_header") {
                    SideHeader(label = "SIDE A", count = sideA.size, accentColor = vibrant)
                }
                itemsIndexed(sideA, key = { _, track -> "a_${track.id}" }) { idx, track ->
                    val globalIndex = album.tracks.indexOfFirst { it.id == track.id }.coerceAtLeast(idx)
                    AlbumTrackRow(
                        indexLabel = "A${idx + 1}",
                        track = track,
                        isCurrent = track.id == currentTrackId,
                        isPlaying = isPlaying && track.id == currentTrackId,
                        isFavorite = track.id in favoriteTrackIds || track.isFavorite,
                        showAudioBadges = showAudioBadges,
                        onPlay = {
                            onPlayTrackIndex(globalIndex)
                            onDismiss()
                        },
                        onToggleFavorite = { onToggleFavorite(track.id) },
                        onAddToCrate = { onAddToCrate(track) }
                    )
                }
            }

            // SIDE B header & tracks
            if (sideB.isNotEmpty()) {
                item(key = "side_b_header") {
                    Spacer(modifier = Modifier.height(6.dp))
                    SideHeader(label = "SIDE B", count = sideB.size, accentColor = vibrant)
                }
                itemsIndexed(sideB, key = { _, track -> "b_${track.id}" }) { idx, track ->
                    val globalIndex = album.tracks.indexOfFirst { it.id == track.id }
                        .coerceAtLeast(sideA.size + idx)
                    AlbumTrackRow(
                        indexLabel = "B${idx + 1}",
                        track = track,
                        isCurrent = track.id == currentTrackId,
                        isPlaying = isPlaying && track.id == currentTrackId,
                        isFavorite = track.id in favoriteTrackIds || track.isFavorite,
                        showAudioBadges = showAudioBadges,
                        onPlay = {
                            onPlayTrackIndex(globalIndex)
                            onDismiss()
                        },
                        onToggleFavorite = { onToggleFavorite(track.id) },
                        onAddToCrate = { onAddToCrate(track) }
                    )
                }
            }
        }
    }
}

@Composable
private fun SideHeader(
    label: String,
    count: Int,
    accentColor: Color
) {
    val colorScheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 6.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(6.dp),
            color = accentColor.copy(alpha = 0.22f)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 1.sp,
                    fontFeatureSettings = "tnum"
                ),
                color = colorScheme.onSurface,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
            )
        }
        Text(
            text = "$count track${if (count == 1) "" else "s"}",
            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
            color = colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun AlbumTrackRow(
    indexLabel: String,
    track: Track,
    isCurrent: Boolean,
    isPlaying: Boolean,
    isFavorite: Boolean,
    showAudioBadges: Boolean,
    onPlay: () -> Unit,
    onToggleFavorite: () -> Unit,
    onAddToCrate: () -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (isCurrent) colorScheme.primaryContainer.copy(alpha = 0.50f) else colorScheme.surfaceContainer,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onPlay)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, end = 6.dp, top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier.width(30.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                if (isPlaying) {
                    Icon(
                        imageVector = Icons.Rounded.Album,
                        contentDescription = "Playing",
                        tint = colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                } else {
                    Text(
                        text = indexLabel,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = FontWeight.Bold,
                            fontFeatureSettings = "tnum"
                        ),
                        color = if (isCurrent) colorScheme.primary else colorScheme.onSurfaceVariant
                    )
                }
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 8.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = track.title,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.SemiBold
                    ),
                    color = if (isCurrent) colorScheme.primary else colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (showAudioBadges) {
                        Text(
                            text = track.codecLabel,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.Bold,
                                fontFeatureSettings = "tnum"
                            ),
                            color = colorScheme.primary.copy(alpha = 0.85f)
                        )
                    }
                    Text(
                        text = formatTimecode(track.durationMs),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFeatureSettings = "tnum"
                        ),
                        color = colorScheme.onSurfaceVariant
                    )
                }
            }

            IconButton(onClick = onToggleFavorite, modifier = Modifier.size(36.dp)) {
                PixelIcon(
                    icon = if (isFavorite) PlatterIcon.HEART_FILLED else PlatterIcon.HEART_OUTLINE,
                    contentDescription = "Favorite",
                    tint = if (isFavorite) colorScheme.primary else colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
            }
            IconButton(onClick = onAddToCrate, modifier = Modifier.size(36.dp)) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.PlaylistAdd,
                    contentDescription = "Add to crate",
                    tint = colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(19.dp)
                )
            }
        }
    }
}
