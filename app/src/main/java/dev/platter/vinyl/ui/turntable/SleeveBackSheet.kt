package dev.platter.vinyl.ui.turntable

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode as AnimRepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.platter.vinyl.model.PlaybackState
import dev.platter.vinyl.model.TurntableSettings
import dev.platter.vinyl.ui.theme.ExactPixelCornerShape
import dev.platter.vinyl.ui.theme.HiResBadge
import dev.platter.vinyl.ui.theme.PixelIcon
import dev.platter.vinyl.ui.theme.PlatterIcon
import dev.platter.vinyl.ui.theme.PlatterInstrumentTagStyle
import dev.platter.vinyl.ui.theme.PlatterShapes
import dev.platter.vinyl.ui.theme.PlatterSurfaceCard
import dev.platter.vinyl.ui.theme.PlatterTabularNumberStyle
import dev.platter.vinyl.ui.theme.PlatterTheme
import dev.platter.vinyl.ui.theme.TurntableArtworkImage
import dev.platter.vinyl.ui.theme.formatDuration
import dev.platter.vinyl.ui.theme.formatFileSize
import dev.platter.vinyl.ui.theme.pixelBevelBorder
import kotlinx.coroutines.flow.StateFlow
import java.util.Locale
import kotlin.math.abs

/**
 * Back face of the vinyl LP sleeve — displays pressing credits, `lyricsSource` badge
 * (`LOCAL .LRC`, `EMBEDDED`, `DOWNLOADED`, `DEMO`), synced auto-scrolling `.lrc` lyrics
 * OR clean plain unsynced lyrics (`timestampMs < 0L`), online lyrics search/download state,
 * manual refresh/fetch button, and a compact Ghostty-styled Hi-Res Signal Telemetry grid!
 */
@Composable
fun SleeveBackSheet(
    playbackState: PlaybackState,
    settings: TurntableSettings,
    onSeekTo: (positionMs: Long) -> Unit,
    modifier: Modifier = Modifier,
    positionMsFlow: StateFlow<Long>? = null,
    onFetchLyrics: () -> Unit = {}
) {
    val track = playbackState.currentTrack
    val lyrics = playbackState.lyrics
    val isFetching = playbackState.isFetchingLyrics
    val isSynced = remember(lyrics) { lyrics.any { it.timestampMs >= 0L } }
    val colorScheme = MaterialTheme.colorScheme
    val ext = PlatterTheme.extendedColors
    val livePositionMs = if (positionMsFlow != null) {
        val pos by positionMsFlow.collectAsState()
        pos
    } else {
        playbackState.positionMs
    }

    val activeLyricIndex = if (!isSynced || lyrics.isEmpty()) {
        -1
    } else {
        lyrics.indexOfLast { it.timestampMs in 0L..livePositionMs }.coerceAtLeast(0)
    }

    val initialScrollIdx = if (isSynced) (activeLyricIndex - 1).coerceAtLeast(0) else 0
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = initialScrollIdx)
    LaunchedEffect(activeLyricIndex, isSynced) {
        if (isSynced && activeLyricIndex >= 0) {
            val target = (activeLyricIndex - 1).coerceAtLeast(0)
            if (settings.reducedMotion) listState.scrollToItem(target)
            else listState.animateScrollToItem(target)
        }
    }

    val tagShape = remember { ExactPixelCornerShape(cornerSize = 4.dp, stepSize = 2.dp) }
    val btnShape = remember { ExactPixelCornerShape(cornerSize = 6.dp, stepSize = 2.dp) }

    PlatterSurfaceCard(
        modifier = modifier.fillMaxSize(),
        shape = PlatterShapes.extraLarge,
        containerColor = colorScheme.surfaceContainerLow,
        borderColor = colorScheme.outline.copy(alpha = 0.65f),
        tonalElevation = 2.dp,
        contentPadding = PaddingValues(0.dp)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Top LP Back-Jacket Header with pressing catalog, lyricsSource tag & fetch button
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                TurntableArtworkImage(
                    artUri = track?.displayArtUri,
                    title = track?.album ?: "Platter",
                    subtitle = track?.artist ?: "",
                    seed = track?.albumId ?: 1L,
                    pixelStyle = settings.pixelStyle,
                    accentColor = colorScheme.primary,
                    secondaryColor = colorScheme.tertiary,
                    shape = PlatterShapes.small,
                    decodeSizePx = 128,
                    modifier = Modifier.size(44.dp)
                )
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        val catNum = "PLTR-${(abs(track?.albumId ?: 10L) % 900 + 100)}"
                        Text(
                            text = catNum,
                            style = PlatterInstrumentTagStyle,
                            color = colorScheme.primary
                        )
                        if (playbackState.lyricsSource.isNotBlank()) {
                            Box(
                                modifier = Modifier
                                    .clip(tagShape)
                                    .background(colorScheme.tertiaryContainer)
                                    .pixelBevelBorder(
                                        borderColor = colorScheme.tertiary.copy(alpha = 0.55f),
                                        highlightColor = ext.pixelHighlight,
                                        cornerSize = 4.dp,
                                        stepSize = 2.dp,
                                        borderWidth = 1.dp
                                    )
                                    .padding(horizontal = 5.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = playbackState.lyricsSource.uppercase(Locale.ROOT),
                                    style = PlatterInstrumentTagStyle.copy(fontSize = 7.sp),
                                    color = colorScheme.onTertiaryContainer,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                    Text(
                        text = track?.album ?: "Unknown Pressing",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = track?.artist ?: "Local Library",
                        style = MaterialTheme.typography.bodySmall,
                        color = colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                // Manual online lyrics refresh / fetch button
                if (track != null) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(btnShape)
                            .background(colorScheme.surfaceContainerHigh)
                            .pixelBevelBorder(
                                borderColor = colorScheme.outline.copy(alpha = 0.58f),
                                highlightColor = ext.pixelHighlight,
                                cornerSize = 6.dp,
                                stepSize = 2.dp,
                                borderWidth = 1.dp
                            )
                            .clickable(enabled = !isFetching, onClick = onFetchLyrics),
                        contentAlignment = Alignment.Center
                    ) {
                        PixelIcon(
                            icon = PlatterIcon.REFRESH,
                            contentDescription = "Search & download lyrics online",
                            tint = if (isFetching) colorScheme.primary else colorScheme.onSurface,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            HorizontalDivider(color = colorScheme.outline.copy(alpha = 0.40f))

            // Synced / Plain Lyrics / Searching / Empty Fetch Area
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                when {
                    isFetching -> {
                        val pulseAlpha = if (settings.reducedMotion) 1f else {
                            rememberInfiniteTransition(label = "lyricsSearch").animateFloat(
                                initialValue = 0.35f,
                                targetValue = 1f,
                                animationSpec = infiniteRepeatable(
                                    animation = tween(650, easing = LinearEasing),
                                    repeatMode = AnimRepeatMode.Reverse
                                ),
                                label = "searchAlpha"
                            ).value
                        }
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(24.dp),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            PixelIcon(
                                icon = PlatterIcon.SEARCH,
                                contentDescription = null,
                                tint = colorScheme.primary,
                                modifier = Modifier.size(30.dp).alpha(pulseAlpha)
                            )
                            Spacer(Modifier.height(10.dp))
                            Text(
                                text = "SEARCHING ONLINE LYRICS...",
                                style = PlatterInstrumentTagStyle,
                                color = colorScheme.primary,
                                textAlign = TextAlign.Center
                            )
                            Spacer(Modifier.height(5.dp))
                            Text(
                                text = "Checking LRCLIB & saving locally for offline spins",
                                style = MaterialTheme.typography.bodySmall,
                                color = colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                        }
                    }

                    lyrics.isEmpty() -> {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(20.dp),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            PixelIcon(
                                icon = PlatterIcon.EQ,
                                contentDescription = null,
                                tint = colorScheme.primary.copy(alpha = 0.85f),
                                modifier = Modifier.size(32.dp)
                            )
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = "No Local Lyrics Found",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = colorScheme.onSurface
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "Checked local .lrc/.txt files and embedded tags.",
                                style = MaterialTheme.typography.bodySmall,
                                color = colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                            if (track != null) {
                                Spacer(Modifier.height(14.dp))
                                Box(
                                    modifier = Modifier
                                        .clip(btnShape)
                                        .background(colorScheme.primary)
                                        .pixelBevelBorder(
                                            borderColor = colorScheme.onPrimary.copy(alpha = 0.25f),
                                            highlightColor = Color.White.copy(alpha = 0.35f),
                                            cornerSize = 6.dp,
                                            stepSize = 2.dp,
                                            borderWidth = 1.5.dp
                                        )
                                        .clickable(onClick = onFetchLyrics)
                                        .padding(horizontal = 14.dp, vertical = 9.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(7.dp)
                                    ) {
                                        PixelIcon(
                                            icon = PlatterIcon.SEARCH,
                                            contentDescription = null,
                                            tint = colorScheme.onPrimary,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Text(
                                            text = "FETCH LYRICS ONLINE",
                                            style = PlatterInstrumentTagStyle.copy(fontSize = 8.5.sp),
                                            color = colorScheme.onPrimary
                                        )
                                    }
                                }
                            }
                        }
                    }

                    else -> {
                        LazyColumn(
                            state = listState,
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            itemsIndexed(
                                items = lyrics,
                                key = { idx, line -> "${idx}_${line.timestampMs}" },
                                contentType = { _, _ -> "lyric_line" }
                            ) { idx, line ->
                                if (line.timestampMs < 0L) {
                                    // Plain unsynced lyrics — clean readable verses without fake 0:00 timestamps
                                    Text(
                                        text = line.text,
                                        style = MaterialTheme.typography.bodyMedium.copy(
                                            lineHeight = 20.sp,
                                            fontWeight = FontWeight.Medium
                                        ),
                                        color = colorScheme.onSurface.copy(alpha = 0.90f),
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 8.dp, vertical = 2.dp)
                                    )
                                } else {
                                    val isActive = idx == activeLyricIndex
                                    val isPast = idx < activeLyricIndex
                                    val textColor by animateColorAsState(
                                        targetValue = when {
                                            isActive -> colorScheme.onSurface
                                            isPast -> colorScheme.onSurfaceVariant.copy(alpha = 0.56f)
                                            else -> colorScheme.onSurfaceVariant.copy(alpha = 0.72f)
                                        },
                                        animationSpec = tween(if (settings.reducedMotion) 0 else 280),
                                        label = "lyricColor"
                                    )

                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(PlatterShapes.small)
                                            .background(
                                                if (isActive) colorScheme.primaryContainer.copy(alpha = 0.72f)
                                                else Color.Transparent
                                            )
                                            .then(
                                                if (isActive) Modifier.pixelBevelBorder(
                                                    borderColor = colorScheme.primary.copy(alpha = 0.58f),
                                                    highlightColor = ext.pixelHighlight,
                                                    cornerSize = 6.dp,
                                                    stepSize = 2.dp,
                                                    borderWidth = 1.dp
                                                ) else Modifier
                                            )
                                            .clickable { onSeekTo(line.timestampMs) }
                                            .padding(horizontal = 10.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.Top,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Text(
                                            text = formatDuration(line.timestampMs),
                                            style = PlatterTabularNumberStyle.copy(
                                                fontSize = 10.sp,
                                                fontWeight = if (isActive) FontWeight.Bold else FontWeight.Normal
                                            ),
                                            color = if (isActive) colorScheme.primary else colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                                            modifier = Modifier
                                                .padding(top = 3.dp)
                                                .width(38.dp)
                                        )
                                        Text(
                                            text = line.text,
                                            style = if (isActive) {
                                                MaterialTheme.typography.titleMedium.copy(
                                                    fontWeight = FontWeight.Bold,
                                                    lineHeight = 21.sp
                                                )
                                            } else {
                                                MaterialTheme.typography.bodyMedium.copy(lineHeight = 19.sp)
                                            },
                                            color = textColor,
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }
                            }
                        }

                        // Soft vertical fade masks top & bottom
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(14.dp)
                                .align(Alignment.TopCenter)
                                .background(
                                    Brush.verticalGradient(listOf(colorScheme.surfaceContainerLow, Color.Transparent))
                                )
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(16.dp)
                                .align(Alignment.BottomCenter)
                                .background(
                                    Brush.verticalGradient(listOf(Color.Transparent, colorScheme.surfaceContainerLow))
                                )
                        )
                    }
                }
            }

            // Compact Bottom Hi-Res Signal Telemetry Card
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp)
                    .clip(PlatterShapes.medium)
                    .pixelBevelBorder(
                        borderColor = colorScheme.outline.copy(alpha = 0.58f),
                        highlightColor = ext.pixelHighlight,
                        shadowColor = Color.Black.copy(alpha = 0.25f),
                        cornerSize = 10.dp,
                        stepSize = 2.dp,
                        borderWidth = 1.dp
                    ),
                shape = PlatterShapes.medium,
                color = colorScheme.surfaceContainerHigh,
                tonalElevation = 1.dp
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            PixelIcon(
                                icon = PlatterIcon.SPARKLES,
                                contentDescription = null,
                                tint = ext.brassAccent,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = "SIGNAL TELEMETRY",
                                style = PlatterInstrumentTagStyle.copy(fontSize = 8.sp),
                                color = colorScheme.onSurfaceVariant
                            )
                        }
                        if (track != null && settings.showAudioBadges) {
                            HiResBadge(
                                text = track.codecLabel,
                                isLossless = track.isLossless
                            )
                        }
                    }
                    if (track != null) {
                        val khzText = if (track.sampleRateHz > 0) {
                            if (track.sampleRateHz % 1000 == 0) "${track.sampleRateHz / 1000} kHz"
                            else String.format(Locale.ROOT, "%.1f kHz", track.sampleRateHz / 1000f)
                        } else "—"
                        val bitrateText = if (track.bitrateKbps > 0) "${track.bitrateKbps} kbps" else "—"
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            TelemetryStat("CODEC", track.codecLabel, Modifier.weight(1f))
                            TelemetryStat("DEPTH", "${track.bitDepth}-bit", Modifier.weight(1f))
                            TelemetryStat("RATE", khzText, Modifier.weight(1f))
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            TelemetryStat("BITRATE", bitrateText, Modifier.weight(1f))
                            TelemetryStat("SIZE", formatFileSize(track.fileSizeBytes), Modifier.weight(1f))
                            TelemetryStat("SPEED", playbackState.rpmSpeed.label, Modifier.weight(1f))
                        }
                        if (track.filePath.isNotBlank()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(colorScheme.surfaceContainerLowest.copy(alpha = 0.7f))
                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                            ) {
                                Text(
                                    text = track.filePath,
                                    style = PlatterTabularNumberStyle.copy(fontSize = 8.5.sp),
                                    color = colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TelemetryStat(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier) {
        Text(
            text = label,
            style = PlatterInstrumentTagStyle.copy(fontSize = 7.5.sp),
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f)
        )
        Text(
            text = value,
            style = PlatterTabularNumberStyle.copy(
                fontSize = 9.5.sp,
                fontWeight = FontWeight.Bold
            ),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
