package dev.platter.vinyl.ui.stats

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.EventSeat
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Nightlight
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Today
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import dev.platter.vinyl.ui.theme.PixelCornerShape
import dev.platter.vinyl.ui.theme.PixelIcon
import dev.platter.vinyl.ui.theme.PlatterIcon
import dev.platter.vinyl.ui.theme.pixelBevelBorder
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.platter.vinyl.model.ArtistStat
import dev.platter.vinyl.model.GenreStat
import dev.platter.vinyl.model.ListeningStatsState
import dev.platter.vinyl.model.PixelStyle
import dev.platter.vinyl.model.PlatterActions
import dev.platter.vinyl.model.Track
import dev.platter.vinyl.model.TrackStat
import dev.platter.vinyl.model.TurntableSettings
import dev.platter.vinyl.ui.theme.TurntableArtworkImage
import java.util.Locale

@Composable
fun StatsScreen(
    stats: ListeningStatsState,
    libraryTracks: List<Track>,
    settings: TurntableSettings,
    actions: PlatterActions,
    onOpenDeck: () -> Unit = {},
    bottomContentPadding: Dp = 186.dp,
    modifier: Modifier = Modifier
) {
    val colorScheme = MaterialTheme.colorScheme
    val maxSongListenMs = remember(stats.topSongs) {
        stats.topSongs.maxOfOrNull { it.totalListenMs }?.coerceAtLeast(1L) ?: 1L
    }
    val maxArtistListenMs = remember(stats.favoriteArtists) {
        stats.favoriteArtists.maxOfOrNull { it.totalListenMs }?.coerceAtLeast(1L) ?: 1L
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = 12.dp,
            bottom = bottomContentPadding
        ),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        // Editorial Header
        item(key = "stats_header", contentType = "header") {
            StatsHeader(
                totalPlays = stats.totalPlays,
                isDemoStats = stats.isDemoStats
            )
        }

        // Empty State when brand-new user has zero recorded listens
        if (stats.totalListenMs == 0L && stats.totalPlays == 0) {
            item(key = "stats_empty", contentType = "empty") {
                Surface(
                    shape = RoundedCornerShape(28.dp),
                    color = colorScheme.surfaceContainerLow,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, colorScheme.outlineVariant.copy(alpha = 0.5f), RoundedCornerShape(28.dp))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.GraphicEq,
                            contentDescription = null,
                            tint = colorScheme.primary,
                            modifier = Modifier.size(44.dp)
                        )
                        Text(
                            text = "Drop the needle to start your log",
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = "Every spin, streak, peak hour, and favorite pressing is tracked privately right here on your device.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
            return@LazyColumn
        }

        // 2x2 Hero Bento Grid (edge-to-edge full phone width)
        item(key = "hero_bento", contentType = "bento") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    BentoStatCard(
                        icon = Icons.Rounded.Schedule,
                        eyebrow = "TOTAL TIME",
                        primaryValue = formatListenDuration(stats.totalListenMs),
                        subtitle = "${stats.totalPlays} spins logged",
                        accentContainer = colorScheme.primaryContainer,
                        accentContent = colorScheme.onPrimaryContainer,
                        modifier = Modifier.weight(1f)
                    )
                    BentoStatCard(
                        icon = Icons.Rounded.Today,
                        eyebrow = "TODAY",
                        primaryValue = formatListenDuration(stats.todayListenMs),
                        subtitle = "Avg ${formatListenDuration(stats.dailyAverageMs)} / day",
                        accentContainer = colorScheme.secondaryContainer,
                        accentContent = colorScheme.onSecondaryContainer,
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    BentoStatCard(
                        icon = Icons.Rounded.LocalFireDepartment,
                        eyebrow = "BEST STREAK",
                        primaryValue = "${stats.longestStreakDays} day${if (stats.longestStreakDays == 1) "" else "s"}",
                        subtitle = if (stats.currentStreakDays > 0) {
                            "Current: ${stats.currentStreakDays}d active"
                        } else {
                            "Spin today to restart"
                        },
                        accentContainer = colorScheme.tertiaryContainer,
                        accentContent = colorScheme.onTertiaryContainer,
                        modifier = Modifier.weight(1f)
                    )
                    BentoStatCard(
                        icon = Icons.Rounded.EventSeat,
                        eyebrow = "TOP SITTING",
                        primaryValue = formatListenDuration(stats.longestSittingMs),
                        subtitle = "${stats.longestSittingTrackCount} tracks · ${formatShortDate(stats.longestSittingDateMs)}",
                        accentContainer = colorScheme.surfaceContainerHighest,
                        accentContent = colorScheme.primary,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Listening Rhythm Card (Peak Day + Peak Time + 7-day + 24-hour Pixel Charts)
        item(key = "rhythm_card", contentType = "rhythm") {
            Surface(
                shape = PixelCornerShape(cornerSize = 10.dp, stepSize = 2.dp),
                color = colorScheme.surfaceContainerLow,
                tonalElevation = 2.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .pixelBevelBorder(
                        borderColor = colorScheme.outlineVariant.copy(alpha = 0.7f),
                        cornerSize = 10.dp,
                        stepSize = 2.dp,
                        borderWidth = 1.5.dp
                    )
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "Listening Rhythm",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = colorScheme.onSurface
                        )
                        Text(
                            text = "When your turntable spins the hardest",
                            style = MaterialTheme.typography.labelSmall,
                            color = colorScheme.onSurfaceVariant
                        )
                    }

                    // Peak Day + Peak Time summary chips
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        PeakHighlightPill(
                            icon = Icons.Rounded.CalendarToday,
                            label = "MOST ACTIVE DAY",
                            value = stats.peakDayLabel,
                            detail = formatListenDuration(stats.peakDayListenMs),
                            modifier = Modifier.weight(1f)
                        )
                        PeakHighlightPill(
                            icon = Icons.Rounded.Nightlight,
                            label = "PEAK WINDOW",
                            value = stats.peakTimeWindowLabel,
                            detail = if (stats.peakHour in 0..23) {
                                val h12 = when {
                                    stats.peakHour == 0 -> "12 AM"
                                    stats.peakHour == 12 -> "12 PM"
                                    stats.peakHour < 12 -> "${stats.peakHour} AM"
                                    else -> "${stats.peakHour - 12} PM"
                                }
                                "PEAK HOUR: $h12"
                            } else {
                                "—"
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }

                    // 7-day pixel-stepped bar chart
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "BY DAY OF WEEK",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.8.sp,
                                fontSize = 10.sp
                            ),
                            color = colorScheme.onSurfaceVariant
                        )
                        DayOfWeekPixelBarChart(
                            breakdown = stats.dayOfWeekBreakdown,
                            peakDayLabel = stats.peakDayLabel
                        )
                    }

                    // 24-hour histogram
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "BY TIME OF DAY (24H)",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.8.sp,
                                fontSize = 10.sp
                            ),
                            color = colorScheme.onSurfaceVariant
                        )
                        HourOfDayPixelChart(
                            breakdown = stats.hourOfDayBreakdown,
                            peakHour = stats.peakHour
                        )
                    }
                }
            }
        }

        // New Favorite Songs Carousel
        if (stats.newFavoriteSongs.isNotEmpty()) {
            item(key = "new_fav_header", contentType = "section_header") {
                SectionTitleRow(
                    title = "New Favorite Songs",
                    subtitle = "Recent discoveries racking up heavy spins"
                )
            }
            item(key = "new_fav_carousel", contentType = "new_fav_carousel") {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    itemsIndexed(
                        items = stats.newFavoriteSongs,
                        key = { _, item -> "new_fav_${item.track.id}" },
                        contentType = { _, _ -> "new_fav_card" }
                    ) { _, stat ->
                        NewFavoriteTrackCard(
                            stat = stat,
                            pixelStyle = settings.pixelStyle,
                            onPlay = {
                                val queue = stats.newFavoriteSongs.map { it.track }
                                val idx = queue.indexOfFirst { it.id == stat.track.id }.coerceAtLeast(0)
                                actions.onPlayTrack(stat.track, queue, idx)
                                onOpenDeck()
                            }
                        )
                    }
                }
            }
        }

        // Most Listened-To Songs
        if (stats.topSongs.isNotEmpty()) {
            item(key = "top_songs_header", contentType = "section_header") {
                SectionTitleRow(
                    title = "Most Listened-To Songs",
                    subtitle = "Your heaviest-rotated tracks"
                )
            }
            itemsIndexed(
                items = stats.topSongs,
                key = { _, item -> "top_song_${item.track.id}" },
                contentType = { _, _ -> "top_song_row" }
            ) { index, stat ->
                TopSongStatRow(
                    rank = index + 1,
                    stat = stat,
                    shareRatio = (stat.totalListenMs.toFloat() / maxSongListenMs.toFloat()).coerceIn(0.08f, 1f),
                    pixelStyle = settings.pixelStyle,
                    onPlay = {
                        val queue = stats.topSongs.map { it.track }
                        actions.onPlayTrack(stat.track, queue, index)
                        onOpenDeck()
                    }
                )
            }
        }

        // Favorite Artists
        if (stats.favoriteArtists.isNotEmpty()) {
            item(key = "fav_artists_header", contentType = "section_header") {
                SectionTitleRow(
                    title = "Favorite Music Artists",
                    subtitle = "Artists who own the platter"
                )
            }
            itemsIndexed(
                items = stats.favoriteArtists,
                key = { _, item -> "fav_artist_${item.artist}" },
                contentType = { _, _ -> "fav_artist_row" }
            ) { index, artistStat ->
                val artistTracks = remember(libraryTracks, artistStat.artist) {
                    libraryTracks.filter { it.artist.equals(artistStat.artist, ignoreCase = true) }
                }
                FavoriteArtistRow(
                    rank = index + 1,
                    stat = artistStat,
                    shareRatio = (artistStat.totalListenMs.toFloat() / maxArtistListenMs.toFloat()).coerceIn(0.08f, 1f),
                    pixelStyle = settings.pixelStyle,
                    onClick = {
                        artistTracks.firstOrNull()?.let { first ->
                            actions.onPlayTrack(first, artistTracks, 0)
                            onOpenDeck()
                        }
                    }
                )
            }
        }

        // Most Listened-To Genres
        if (stats.topGenres.isNotEmpty()) {
            item(key = "top_genres_card", contentType = "genres_card") {
                Surface(
                    shape = RoundedCornerShape(26.dp),
                    color = colorScheme.surfaceContainerLow,
                    tonalElevation = 2.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(
                            width = 1.dp,
                            color = colorScheme.outlineVariant.copy(alpha = 0.5f),
                            shape = RoundedCornerShape(26.dp)
                        )
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "Most Listened-To Genres",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = colorScheme.onSurface
                            )
                            Text(
                                text = "Proportional share of total listening time",
                                style = MaterialTheme.typography.labelSmall,
                                color = colorScheme.onSurfaceVariant
                            )
                        }
                        val topShare = stats.topGenres.maxOfOrNull { it.sharePercent }?.coerceAtLeast(1f) ?: 1f
                        stats.topGenres.forEachIndexed { idx, genreStat ->
                            GenreShareBar(
                                rank = idx + 1,
                                stat = genreStat,
                                barFraction = (genreStat.sharePercent / topShare).coerceIn(0.06f, 1f)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StatsHeader(
    totalPlays: Int,
    isDemoStats: Boolean
) {
    val colorScheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = "Stats",
                style = MaterialTheme.typography.headlineLarge.copy(
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.8).sp
                ),
                color = colorScheme.onSurface
            )
            Text(
                text = "Your on-device listening log & vinyl habits",
                style = MaterialTheme.typography.bodySmall,
                color = colorScheme.onSurfaceVariant
            )
        }
        Surface(
            shape = CircleShape,
            color = if (isDemoStats) colorScheme.secondaryContainer else colorScheme.primaryContainer
        ) {
            Text(
                text = if (isDemoStats) "DEMO LOG" else "$totalPlays SPINS",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.6.sp,
                    fontFeatureSettings = "tnum"
                ),
                color = if (isDemoStats) colorScheme.onSecondaryContainer else colorScheme.onPrimaryContainer,
                modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp)
            )
        }
    }
}

@Composable
private fun BentoStatCard(
    icon: ImageVector,
    eyebrow: String,
    primaryValue: String,
    subtitle: String,
    accentContainer: Color,
    accentContent: Color,
    modifier: Modifier = Modifier
) {
    val colorScheme = MaterialTheme.colorScheme
    Surface(
        shape = PixelCornerShape(cornerSize = 10.dp, stepSize = 2.dp),
        color = colorScheme.surfaceContainerLow,
        tonalElevation = 2.dp,
        modifier = modifier
            .pixelBevelBorder(
                borderColor = colorScheme.outlineVariant.copy(alpha = 0.65f),
                cornerSize = 10.dp,
                stepSize = 2.dp,
                borderWidth = 1.5.dp
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .background(accentContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = accentContent,
                        modifier = Modifier.size(16.dp)
                    )
                }
                Text(
                    text = eyebrow,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.5.sp
                    ),
                    color = colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = primaryValue,
                style = MaterialTheme.typography.headlineSmall.copy(
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = (-0.5).sp,
                    fontFeatureSettings = "tnum"
                ),
                color = colorScheme.onSurface,
                maxLines = 1
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFeatureSettings = "tnum"
                ),
                color = colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun PeakHighlightPill(
    icon: ImageVector,
    label: String,
    value: String,
    detail: String,
    modifier: Modifier = Modifier
) {
    val colorScheme = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = colorScheme.surfaceContainer,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = colorScheme.primary,
                    modifier = Modifier.size(13.dp)
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.5.sp
                    ),
                    color = colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall.copy(
                    fontWeight = FontWeight.Bold
                ),
                color = colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = detail,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFeatureSettings = "tnum"
                ),
                color = colorScheme.primary
            )
        }
    }
}

@Composable
private fun SectionTitleRow(
    title: String,
    subtitle: String
) {
    val colorScheme = MaterialTheme.colorScheme
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium.copy(
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.3).sp
            ),
            color = colorScheme.onSurface
        )
        Text(
            text = subtitle,
            style = MaterialTheme.typography.labelSmall,
            color = colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun NewFavoriteTrackCard(
    stat: TrackStat,
    pixelStyle: PixelStyle,
    onPlay: () -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    val track = stat.track
    Surface(
        shape = PixelCornerShape(cornerSize = 10.dp, stepSize = 2.dp),
        color = colorScheme.surfaceContainerLow,
        modifier = Modifier
            .width(152.dp)
            .pixelBevelBorder(
                borderColor = colorScheme.outlineVariant.copy(alpha = 0.6f),
                cornerSize = 10.dp,
                stepSize = 2.dp,
                borderWidth = 1.dp
            )
            .clip(PixelCornerShape(cornerSize = 10.dp, stepSize = 2.dp))
            .clickable(onClick = onPlay)
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f)
                    .clip(RoundedCornerShape(14.dp))
            ) {
                TurntableArtworkImage(
                    artUri = track.displayArtUri,
                    title = track.album,
                    subtitle = track.artist,
                    seed = track.albumId,
                    pixelStyle = pixelStyle,
                    circularLabel = false,
                    accentColor = colorScheme.primary,
                    secondaryColor = colorScheme.tertiary,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxSize()
                )
                Surface(
                    shape = CircleShape,
                    color = Color.Black.copy(alpha = 0.68f),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(6.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Favorite,
                            contentDescription = null,
                            tint = colorScheme.primary,
                            modifier = Modifier.size(10.dp)
                        )
                        Text(
                            text = "NEW FAV",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 8.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 0.4.sp
                            ),
                            color = Color.White
                        )
                    }
                }
                Surface(
                    shape = CircleShape,
                    color = colorScheme.primary,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(6.dp)
                        .size(28.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = "Play ${track.title}",
                            tint = colorScheme.onPrimary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Text(
                    text = track.title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = track.artist,
                    style = MaterialTheme.typography.labelSmall,
                    color = colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${stat.playCount} plays · ${formatListenDuration(stat.totalListenMs)}",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 10.sp,
                        fontFeatureSettings = "tnum"
                    ),
                    color = colorScheme.primary
                )
            }
        }
    }
}

@Composable
private fun TopSongStatRow(
    rank: Int,
    stat: TrackStat,
    shareRatio: Float,
    pixelStyle: PixelStyle,
    onPlay: () -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    val track = stat.track
    Surface(
        shape = PixelCornerShape(cornerSize = 8.dp, stepSize = 2.dp),
        color = colorScheme.surfaceContainerLow,
        modifier = Modifier
            .fillMaxWidth()
            .pixelBevelBorder(
                borderColor = colorScheme.outlineVariant.copy(alpha = 0.55f),
                cornerSize = 8.dp,
                stepSize = 2.dp,
                borderWidth = 1.dp
            )
            .clip(PixelCornerShape(cornerSize = 8.dp, stepSize = 2.dp))
            .clickable(onClick = onPlay)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "$rank",
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = FontWeight.ExtraBold,
                        fontFeatureSettings = "tnum"
                    ),
                    color = if (rank <= 3) colorScheme.primary else colorScheme.onSurfaceVariant,
                    modifier = Modifier.width(20.dp),
                    textAlign = TextAlign.Center
                )

                TurntableArtworkImage(
                    artUri = track.displayArtUri,
                    title = track.album,
                    subtitle = track.artist,
                    seed = track.albumId,
                    pixelStyle = pixelStyle,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.size(44.dp)
                )

                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                    Text(
                        text = track.title,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = track.artist,
                        style = MaterialTheme.typography.bodySmall,
                        color = colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "${stat.playCount} plays",
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = FontWeight.Bold,
                            fontFeatureSettings = "tnum"
                        ),
                        color = colorScheme.onSurface
                    )
                    Text(
                        text = formatListenDuration(stat.totalListenMs),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFeatureSettings = "tnum"
                        ),
                        color = colorScheme.primary
                    )
                }
            }

            // Proportional Material You meter bar
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(5.dp)
                    .clip(CircleShape)
                    .background(colorScheme.surfaceContainerHighest)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(shareRatio)
                        .height(5.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.horizontalGradient(
                                listOf(colorScheme.primary, colorScheme.tertiary)
                            )
                        )
                )
            }
        }
    }
}

@Composable
private fun FavoriteArtistRow(
    rank: Int,
    stat: ArtistStat,
    shareRatio: Float,
    pixelStyle: PixelStyle,
    onClick: () -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    val seedColor = stat.seedColorArgb?.let { Color(it) } ?: colorScheme.primary
    Surface(
        shape = PixelCornerShape(cornerSize = 8.dp, stepSize = 2.dp),
        color = colorScheme.surfaceContainerLow,
        modifier = Modifier
            .fillMaxWidth()
            .pixelBevelBorder(
                borderColor = colorScheme.outlineVariant.copy(alpha = 0.55f),
                cornerSize = 8.dp,
                stepSize = 2.dp,
                borderWidth = 1.dp
            )
            .clip(PixelCornerShape(cornerSize = 8.dp, stepSize = 2.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "$rank",
                style = MaterialTheme.typography.titleSmall.copy(
                    fontWeight = FontWeight.ExtraBold,
                    fontFeatureSettings = "tnum"
                ),
                color = if (rank == 1) colorScheme.primary else colorScheme.onSurfaceVariant,
                modifier = Modifier.width(20.dp),
                textAlign = TextAlign.Center
            )

            TurntableArtworkImage(
                artUri = stat.coverArtUri,
                title = stat.artist,
                subtitle = "${stat.playCount} plays",
                seed = stat.artist.hashCode().toLong(),
                pixelStyle = pixelStyle,
                circularLabel = false,
                accentColor = seedColor,
                secondaryColor = colorScheme.tertiary,
                shape = CircleShape,
                modifier = Modifier.size(46.dp)
            )

            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stat.artist,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = formatListenDuration(stat.totalListenMs),
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = FontWeight.Bold,
                            fontFeatureSettings = "tnum"
                        ),
                        color = colorScheme.primary
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(5.dp)
                        .clip(CircleShape)
                        .background(colorScheme.surfaceContainerHighest)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(shareRatio)
                            .height(5.dp)
                            .clip(CircleShape)
                            .background(seedColor)
                    )
                }
                Text(
                    text = "${stat.playCount} spins",
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun GenreShareBar(
    rank: Int,
    stat: GenreStat,
    barFraction: Float
) {
    val colorScheme = MaterialTheme.colorScheme
    val barColor = when (rank % 3) {
        1 -> colorScheme.primary
        2 -> colorScheme.secondary
        else -> colorScheme.tertiary
    }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Album,
                    contentDescription = null,
                    tint = barColor,
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = stat.genre,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = colorScheme.onSurface
                )
            }
            Text(
                text = "${String.format(Locale.ROOT, "%.1f", stat.sharePercent)}% · ${formatListenDuration(stat.totalListenMs)}",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.SemiBold,
                    fontFeatureSettings = "tnum"
                ),
                color = colorScheme.onSurfaceVariant
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(CircleShape)
                .background(colorScheme.surfaceContainerHighest)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(barFraction)
                    .height(8.dp)
                    .clip(CircleShape)
                    .background(barColor)
            )
        }
    }
}
