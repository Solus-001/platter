package dev.platter.vinyl.ui.crates

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.ImageSearch
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RemoveCircleOutline
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import dev.platter.vinyl.model.AlbumCrate
import dev.platter.vinyl.model.ArtistCrate
import dev.platter.vinyl.model.FolderCrate
import dev.platter.vinyl.model.LibraryState
import dev.platter.vinyl.model.PixelStyle
import dev.platter.vinyl.model.PlaybackState
import dev.platter.vinyl.model.PlatterActions
import dev.platter.vinyl.model.Track
import dev.platter.vinyl.model.TurntableSettings
import dev.platter.vinyl.model.UserCrate
import dev.platter.vinyl.ui.theme.PixelCornerShape
import dev.platter.vinyl.ui.theme.PixelIcon
import dev.platter.vinyl.ui.theme.PlatterIcon
import dev.platter.vinyl.ui.theme.pixelBevelBorder
import kotlin.math.abs

enum class CrateFilterTab(val label: String) {
    ALBUMS("Albums"),
    TRACKS("Tracks"),
    ARTISTS("Artists"),
    FOLDERS("Folders"),
    MY_CRATES("My Crates")
}

@Composable
fun CratesScreen(
    libraryState: LibraryState,
    playbackState: PlaybackState,
    settings: TurntableSettings,
    actions: PlatterActions,
    onRequestAudioPermission: () -> Unit,
    onOpenDeck: () -> Unit = {},
    onNotify: (String) -> Unit = {},
    bottomContentPadding: Dp = 176.dp,
    modifier: Modifier = Modifier
) {
    val colorScheme = MaterialTheme.colorScheme
    val haptics = LocalHapticFeedback.current

    var activeTab by remember { mutableStateOf(CrateFilterTab.ALBUMS) }
    var selectedAlbum by remember { mutableStateOf<AlbumCrate?>(null) }
    var selectedArtist by remember { mutableStateOf<ArtistCrate?>(null) }
    var selectedFolder by remember { mutableStateOf<FolderCrate?>(null) }
    var selectedUserCrate by remember { mutableStateOf<UserCrate?>(null) }
    var trackForCrateDialog by remember { mutableStateOf<Track?>(null) }
    var showCreateCrateDialog by remember { mutableStateOf(false) }
    var cratePendingDelete by remember { mutableStateOf<UserCrate?>(null) }
    var showSortSheet by remember { mutableStateOf(false) }

    val albumsById = remember(libraryState.albums) { libraryState.albums.associateBy { it.albumId } }
    val tracksById = remember(libraryState.tracks) { libraryState.tracks.associateBy { it.id } }

    val filteredAlbums = remember(libraryState.albums, libraryState.searchQuery) {
        filterAlbums(libraryState.albums, libraryState.searchQuery)
    }
    val filteredTracks = remember(libraryState.tracks, libraryState.searchQuery) {
        filterTracks(libraryState.tracks, libraryState.searchQuery)
    }
    val filteredArtists = remember(libraryState.artists, libraryState.searchQuery) {
        filterArtists(libraryState.artists, libraryState.searchQuery)
    }
    val filteredFolders = remember(libraryState.folders, libraryState.searchQuery) {
        filterFolders(libraryState.folders, libraryState.searchQuery)
    }
    val filteredCrates = remember(libraryState.userCrates, libraryState.searchQuery) {
        val q = libraryState.searchQuery.trim().lowercase()
        if (q.isEmpty()) libraryState.userCrates
        else libraryState.userCrates.filter {
            it.name.lowercase().contains(q) || it.description.lowercase().contains(q)
        }
    }

    val needsPermissionHero = !libraryState.hasAudioPermission && !libraryState.isUsingDemoCrates
    val showEmptyState = !needsPermissionHero && libraryState.tracks.isEmpty() && !libraryState.isScanning

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = 12.dp, bottom = bottomContentPadding),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Expressive Greeting Header + Search Pill
        item(key = "crates_header", contentType = "header") {
            Column(
                modifier = Modifier.padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                CratesTopHeader(
                    trackCount = libraryState.tracks.size,
                    isDemoMode = libraryState.isUsingDemoCrates,
                    isScanning = libraryState.isScanning,
                    showFetchArtAction = settings.autoFetchMissingArtwork && libraryState.albums.isNotEmpty(),
                    onFetchMissingArt = {
                        actions.onFetchMissingArtwork()
                        onNotify("Searching missing album covers…")
                    },
                    onRescan = {
                        actions.onRescanLibrary()
                        onNotify("Scanning local crates…")
                    }
                )

                if (!needsPermissionHero) {
                    SearchPillBar(
                        query = libraryState.searchQuery,
                        onQueryChange = actions.onSearchQueryChange
                    )
                }
            }
        }

        // Demo mode subtle switch bar if no storage permission yet
        if (libraryState.isUsingDemoCrates && !libraryState.hasAudioPermission) {
            item(key = "demo_banner", contentType = "demo_banner") {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = colorScheme.secondaryContainer.copy(alpha = 0.65f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .clickable(onClick = onRequestAudioPermission)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.FolderOpen,
                                contentDescription = null,
                                tint = colorScheme.onSecondaryContainer,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Previewing demo crates — tap to load your local audio",
                                style = MaterialTheme.typography.labelMedium,
                                color = colorScheme.onSecondaryContainer,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Text(
                            text = "Grant",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = colorScheme.primary,
                            modifier = Modifier.padding(start = 8.dp)
                        )
                    }
                }
            }
        }

        // Permission Hero Card (first launch without permission or demo crates)
        if (needsPermissionHero) {
            item(key = "permission_hero", contentType = "permission_hero") {
                PermissionCrateHero(
                    onGrantPermission = onRequestAudioPermission,
                    onLoadDemoCrates = {
                        actions.onLoadDemoCrates()
                        onNotify("Loaded demo vinyl crates")
                    },
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }
            return@LazyColumn
        }

        // Empty State (permission granted, 0 local audio files)
        if (showEmptyState) {
            item(key = "empty_library", contentType = "empty_state") {
                EmptyLibraryCard(
                    onRescan = actions.onRescanLibrary,
                    onLoadDemoCrates = {
                        actions.onLoadDemoCrates()
                        onNotify("Loaded demo vinyl crates")
                    },
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }
            return@LazyColumn
        }

        // 3D Crate Flipper Hero Carousel (hidden while typing search query)
        if (libraryState.searchQuery.isBlank() && filteredAlbums.isNotEmpty()) {
            item(key = "crate_flipper", contentType = "crate_flipper") {
                CrateFlipperSection(
                    albums = filteredAlbums,
                    currentAlbumId = playbackState.currentTrack?.albumId,
                    isPlaying = playbackState.isPlaying,
                    pixelStyle = settings.pixelStyle,
                    showAudioBadges = settings.showAudioBadges,
                    reducedMotion = settings.reducedMotion,
                    onOpenAlbum = { selectedAlbum = it },
                    onPlayAlbum = { album ->
                        actions.onPlayAlbum(album, 0)
                        onOpenDeck()
                    }
                )
            }
        }

        // Expressive Filter Pill Bar
        item(key = "filter_chips", contentType = "filter_chips") {
            FilterChipStrip(
                activeTab = activeTab,
                onSelectTab = { tab ->
                    if (settings.hapticsEnabled) {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    }
                    activeTab = tab
                    selectedFolder = null
                }
            )
        }

        // Compact Sort Pill + One-Tap Asc/Desc Toggle
        item(key = "sort_bar", contentType = "sort_bar") {
            val countLabel = when (activeTab) {
                CrateFilterTab.ALBUMS -> "${filteredAlbums.size} LP${if (filteredAlbums.size == 1) "" else "s"}"
                CrateFilterTab.TRACKS -> "${filteredTracks.size} track${if (filteredTracks.size == 1) "" else "s"}"
                CrateFilterTab.ARTISTS -> "${filteredArtists.size} artist${if (filteredArtists.size == 1) "" else "s"}"
                CrateFilterTab.FOLDERS -> "${filteredFolders.size} folder${if (filteredFolders.size == 1) "" else "s"}"
                CrateFilterTab.MY_CRATES -> "${filteredCrates.size} crate${if (filteredCrates.size == 1) "" else "s"}"
            }
            CompactSortBar(
                sortOption = libraryState.sortOption,
                resultCountLabel = countLabel,
                onOpenSortSheet = { showSortSheet = true },
                onToggleDirection = {
                    if (settings.hapticsEnabled) {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    }
                    actions.onToggleSortDirection()
                }
            )
        }

        // Active Tab Body
        when (activeTab) {
            CrateFilterTab.ALBUMS -> {
                if (filteredAlbums.isEmpty()) {
                    item(key = "no_albums", contentType = "empty_search") {
                        NoSearchResultsCard(label = "No albums match \"${libraryState.searchQuery}\"")
                    }
                } else {
                    val rows = filteredAlbums.chunked(2)
                    itemsIndexed(
                        items = rows,
                        key = { idx, pair -> "album_row_${pair.first().albumId}_$idx" },
                        contentType = { _, _ -> "album_row" }
                    ) { _, pair ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            pair.forEach { album ->
                                VinylSleeveCard(
                                    album = album,
                                    isActiveAlbum = playbackState.currentTrack?.albumId == album.albumId,
                                    isPlaying = playbackState.isPlaying,
                                    pixelStyle = settings.pixelStyle,
                                    showAudioBadges = settings.showAudioBadges,
                                    reducedMotion = settings.reducedMotion,
                                    onClick = { selectedAlbum = album },
                                    onPlayClick = {
                                        actions.onPlayAlbum(album, 0)
                                        onOpenDeck()
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            if (pair.size == 1) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }

            CrateFilterTab.TRACKS -> {
                if (filteredTracks.isEmpty()) {
                    item(key = "no_tracks", contentType = "empty_search") {
                        NoSearchResultsCard(label = "No tracks match \"${libraryState.searchQuery}\"")
                    }
                } else {
                    itemsIndexed(
                        items = filteredTracks,
                        key = { _, track -> "track_${track.id}" },
                        contentType = { _, _ -> "track_row" }
                    ) { index, track ->
                        val album = albumsById[track.albumId]
                        TrackCrateRow(
                            track = track,
                            accentColor = album?.vibrantColorArgb?.let { Color(it) } ?: colorScheme.primary,
                            dominantColor = album?.dominantColorArgb?.let { Color(it) } ?: colorScheme.primaryContainer,
                            isCurrent = playbackState.currentTrack?.id == track.id,
                            isPlaying = playbackState.isPlaying && playbackState.currentTrack?.id == track.id,
                            isFavorite = track.id in libraryState.favoriteTrackIds || track.isFavorite,
                            pixelStyle = settings.pixelStyle,
                            showAudioBadges = settings.showAudioBadges,
                            onPlay = {
                                actions.onPlayTrack(track, filteredTracks, index)
                            },
                            onToggleFavorite = { actions.onToggleFavorite(track.id) },
                            onPlayNext = {
                                actions.onPlayTrackNext(track)
                                onNotify("Queued next: ${track.title}")
                            },
                            onAddToQueue = {
                                actions.onAddToQueue(track)
                                onNotify("Added to queue: ${track.title}")
                            },
                            onAddToCrate = { trackForCrateDialog = track },
                            modifier = Modifier.padding(horizontal = 16.dp)
                        )
                    }
                }
            }

            CrateFilterTab.ARTISTS -> {
                if (filteredArtists.isEmpty()) {
                    item(key = "no_artists", contentType = "empty_search") {
                        NoSearchResultsCard(label = "No artists match \"${libraryState.searchQuery}\"")
                    }
                } else {
                    val rows = filteredArtists.chunked(2)
                    itemsIndexed(
                        items = rows,
                        key = { idx, pair -> "artist_row_${pair.first().name}_$idx" },
                        contentType = { _, _ -> "artist_row" }
                    ) { _, pair ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            pair.forEach { artist ->
                                val leadAlbum = artist.tracks.firstOrNull()?.albumId?.let { albumsById[it] }
                                ArtistSleeveCard(
                                    artist = artist,
                                    dominantColor = leadAlbum?.dominantColorArgb?.let { Color(it) } ?: colorScheme.primaryContainer,
                                    vibrantColor = leadAlbum?.vibrantColorArgb?.let { Color(it) } ?: colorScheme.primary,
                                    pixelStyle = settings.pixelStyle,
                                    onClick = { selectedArtist = artist },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            if (pair.size == 1) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }

            CrateFilterTab.FOLDERS -> {
                val activeFolder = selectedFolder
                if (activeFolder == null) {
                    if (filteredFolders.isEmpty()) {
                        item(key = "no_folders", contentType = "empty_search") {
                            NoSearchResultsCard(label = "No folders match \"${libraryState.searchQuery}\"")
                        }
                    } else {
                        items(
                            items = filteredFolders,
                            key = { "folder_${it.path}" },
                            contentType = { "folder_row" }
                        ) { folder ->
                            FolderCrateRow(
                                folder = folder,
                                onClick = { selectedFolder = folder },
                                onPlayFolder = {
                                    folder.tracks.firstOrNull()?.let { first ->
                                        actions.onPlayTrack(first, folder.tracks, 0)
                                        onOpenDeck()
                                    }
                                },
                                modifier = Modifier.padding(horizontal = 16.dp)
                            )
                        }
                    }
                } else {
                    item(key = "folder_breadcrumb", contentType = "folder_breadcrumb") {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = colorScheme.surfaceContainerLow,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    IconButton(onClick = { selectedFolder = null }) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                            contentDescription = "All folders"
                                        )
                                    }
                                    Column {
                                        Text(
                                            text = activeFolder.displayName,
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                            color = colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = activeFolder.path,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                FilledTonalButton(
                                    onClick = {
                                        activeFolder.tracks.firstOrNull()?.let { first ->
                                            actions.onPlayTrack(first, activeFolder.tracks, 0)
                                            onOpenDeck()
                                        }
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                                ) {
                                    Icon(Icons.Rounded.PlayArrow, null, Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Play")
                                }
                            }
                        }
                    }

                    itemsIndexed(
                        items = activeFolder.tracks,
                        key = { _, track -> "folder_track_${track.id}" },
                        contentType = { _, _ -> "track_row" }
                    ) { idx, track ->
                        val album = albumsById[track.albumId]
                        TrackCrateRow(
                            track = track,
                            accentColor = album?.vibrantColorArgb?.let { Color(it) } ?: colorScheme.primary,
                            dominantColor = album?.dominantColorArgb?.let { Color(it) } ?: colorScheme.primaryContainer,
                            isCurrent = playbackState.currentTrack?.id == track.id,
                            isPlaying = playbackState.isPlaying && playbackState.currentTrack?.id == track.id,
                            isFavorite = track.id in libraryState.favoriteTrackIds || track.isFavorite,
                            pixelStyle = settings.pixelStyle,
                            showAudioBadges = settings.showAudioBadges,
                            onPlay = { actions.onPlayTrack(track, activeFolder.tracks, idx) },
                            onToggleFavorite = { actions.onToggleFavorite(track.id) },
                            onPlayNext = {
                                actions.onPlayTrackNext(track)
                                onNotify("Queued next: ${track.title}")
                            },
                            onAddToQueue = {
                                actions.onAddToQueue(track)
                                onNotify("Added to queue: ${track.title}")
                            },
                            onAddToCrate = { trackForCrateDialog = track },
                            modifier = Modifier.padding(horizontal = 16.dp)
                        )
                    }
                }
            }

            CrateFilterTab.MY_CRATES -> {
                item(key = "new_crate_btn", contentType = "new_crate_btn") {
                    FilledTonalButton(
                        onClick = { showCreateCrateDialog = true },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                            .height(50.dp),
                        shape = RoundedCornerShape(18.dp)
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("New Record Crate", fontWeight = FontWeight.SemiBold)
                    }
                }

                if (filteredCrates.isEmpty()) {
                    item(key = "no_crates", contentType = "empty_search") {
                        NoSearchResultsCard(label = "No custom crates yet. Tap above to build a shelf!")
                    }
                } else {
                    items(
                        items = filteredCrates,
                        key = { "user_crate_${it.id}" },
                        contentType = { "user_crate" }
                    ) { crate ->
                        val crateTracks = crate.trackIds.mapNotNull { tracksById[it] }
                        val firstAlbum = crateTracks.firstOrNull()?.albumId?.let { albumsById[it] }
                        UserCrateCard(
                            crate = crate,
                            trackCount = crateTracks.size,
                            dominantColor = firstAlbum?.dominantColorArgb?.let { Color(it) } ?: colorScheme.primaryContainer,
                            vibrantColor = firstAlbum?.vibrantColorArgb?.let { Color(it) } ?: colorScheme.primary,
                            pixelStyle = settings.pixelStyle,
                            onClick = { selectedUserCrate = crate },
                            onPlay = {
                                if (crateTracks.isNotEmpty()) {
                                    actions.onPlayCrate(crate, 0)
                                    onOpenDeck()
                                }
                            },
                            onDelete = { cratePendingDelete = crate },
                            modifier = Modifier.padding(horizontal = 16.dp)
                        )
                    }
                }
            }
        }
    }

    // Album Detail Sheet (Side A / Side B)
    selectedAlbum?.let { album ->
        AlbumDetailSheet(
            album = album,
            currentTrackId = playbackState.currentTrack?.id,
            isPlaying = playbackState.isPlaying,
            favoriteTrackIds = libraryState.favoriteTrackIds,
            pixelStyle = settings.pixelStyle,
            showAudioBadges = settings.showAudioBadges,
            onDismiss = { selectedAlbum = null },
            onPlayTrackIndex = { startIndex ->
                actions.onPlayAlbum(album, startIndex)
                onOpenDeck()
            },
            onShufflePlay = {
                if (album.tracks.isNotEmpty()) {
                    val shuffled = album.tracks.shuffled()
                    actions.onPlayTrack(shuffled.first(), shuffled, 0)
                    onOpenDeck()
                }
            },
            onToggleFavorite = actions.onToggleFavorite,
            onAddToCrate = { track -> trackForCrateDialog = track },
            onFetchAlbumArt = {
                actions.onFetchArtworkForAlbum(album)
                onNotify("Searching cover art for ${album.title}…")
            }
        )
    }

    // Artist Detail Sheet
    selectedArtist?.let { artist ->
        ArtistDetailSheet(
            artist = artist,
            albums = libraryState.albums.filter { it.artist == artist.name },
            currentTrackId = playbackState.currentTrack?.id,
            isPlaying = playbackState.isPlaying,
            pixelStyle = settings.pixelStyle,
            onDismiss = { selectedArtist = null },
            onSelectAlbum = {
                selectedArtist = null
                selectedAlbum = it
            },
            onPlayTrack = { track, index ->
                actions.onPlayTrack(track, artist.tracks, index)
                selectedArtist = null
                onOpenDeck()
            }
        )
    }

    // User Crate Detail Sheet
    selectedUserCrate?.let { liveRef ->
        val currentCrate = libraryState.userCrates.find { it.id == liveRef.id } ?: liveRef
        val crateTracks = currentCrate.trackIds.mapNotNull { tracksById[it] }
        UserCrateDetailSheet(
            crate = currentCrate,
            tracks = crateTracks,
            currentTrackId = playbackState.currentTrack?.id,
            isPlaying = playbackState.isPlaying,
            onDismiss = { selectedUserCrate = null },
            onPlayTrack = { _, idx ->
                actions.onPlayCrate(currentCrate, idx)
                selectedUserCrate = null
                onOpenDeck()
            },
            onRemoveTrack = { trackId ->
                actions.onRemoveTrackFromCrate(currentCrate.id, trackId)
            }
        )
    }

    // Dialogs
    if (showCreateCrateDialog) {
        CreateCrateDialog(
            onDismiss = { showCreateCrateDialog = false },
            onCreate = { name, desc ->
                actions.onCreateCrate(name, desc)
                onNotify("Created crate \"$name\"")
            }
        )
    }

    trackForCrateDialog?.let { track ->
        AddToCrateDialog(
            track = track,
            crates = libraryState.userCrates,
            onDismiss = { trackForCrateDialog = null },
            onAddToCrate = { crateId, trackId ->
                actions.onAddTrackToCrate(crateId, trackId)
                onNotify("Added \"${track.title}\" to crate")
            },
            onCreateCrateRequested = { showCreateCrateDialog = true }
        )
    }

    cratePendingDelete?.let { crate ->
        DeleteCrateConfirmDialog(
            crate = crate,
            onDismiss = { cratePendingDelete = null },
            onConfirmDelete = {
                actions.onDeleteCrate(crate.id)
                onNotify("Removed crate \"${crate.name}\"")
            }
        )
    }

    if (showSortSheet) {
        SortBottomSheet(
            currentOption = libraryState.sortOption,
            onDismiss = { showSortSheet = false },
            onSelectSortOption = { option ->
                actions.onSetSortOption(option)
                onNotify("Sorted by ${option.criterion.displayName} · ${option.activeLabel}")
            }
        )
    }
}

@Composable
private fun CratesTopHeader(
    trackCount: Int,
    isDemoMode: Boolean,
    isScanning: Boolean,
    showFetchArtAction: Boolean,
    onFetchMissingArt: () -> Unit,
    onRescan: () -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    val spinTransition = rememberInfiniteTransition(label = "rescan_spin")
    val spinDeg by spinTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(900, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "rescan_deg"
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Tiny hi-bit pixel vinyl logo mark
            Canvas(modifier = Modifier.size(34.dp)) {
                val c = Offset(size.width / 2f, size.height / 2f)
                val r = size.minDimension / 2f
                drawCircle(color = Color(0xFF16161B), radius = r, center = c)
                drawCircle(
                    color = colorScheme.primary.copy(alpha = 0.25f),
                    radius = r * 0.84f,
                    center = c,
                    style = androidx.compose.ui.graphics.drawscope.Stroke(width = 2.dp.toPx())
                )
                drawCircle(color = colorScheme.primary, radius = r * 0.36f, center = c)
                drawCircle(color = colorScheme.surface, radius = r * 0.11f, center = c)
            }

            Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Text(
                    text = "Platter",
                    style = MaterialTheme.typography.headlineMedium.copy(
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = (-0.9).sp
                    ),
                    color = colorScheme.onSurface
                )
                Surface(
                    shape = CircleShape,
                    color = colorScheme.surfaceContainerHighest
                ) {
                    Text(
                        text = if (isDemoMode) "$trackCount DEMO TRACKS" else "$trackCount LOCAL",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.6.sp,
                            fontFeatureSettings = "tnum"
                        ),
                        color = colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            val actionShape = remember { PixelCornerShape(cornerSize = 6.dp, stepSize = 2.dp) }
            if (showFetchArtAction) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(actionShape)
                        .background(colorScheme.surfaceContainerHigh)
                        .pixelBevelBorder(
                            borderColor = colorScheme.outlineVariant.copy(alpha = 0.6f),
                            cornerSize = 6.dp,
                            stepSize = 2.dp,
                            borderWidth = 1.dp
                        )
                        .clickable(onClick = onFetchMissingArt),
                    contentAlignment = Alignment.Center
                ) {
                    PixelIcon(
                        icon = PlatterIcon.ART_SEARCH,
                        contentDescription = "Find missing album covers",
                        tint = colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(actionShape)
                    .background(colorScheme.surfaceContainerHigh)
                    .pixelBevelBorder(
                        borderColor = colorScheme.outlineVariant.copy(alpha = 0.6f),
                        cornerSize = 6.dp,
                        stepSize = 2.dp,
                        borderWidth = 1.dp
                    )
                    .clickable(onClick = onRescan),
                contentAlignment = Alignment.Center
            ) {
                PixelIcon(
                    icon = PlatterIcon.REFRESH,
                    contentDescription = "Rescan local audio",
                    tint = colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .size(18.dp)
                        .then(if (isScanning) Modifier.rotate(spinDeg) else Modifier)
                )
            }
        }
    }
}

@Composable
private fun SearchPillBar(
    query: String,
    onQueryChange: (String) -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    val barShape = remember { PixelCornerShape(cornerSize = 8.dp, stepSize = 2.dp) }
    Surface(
        shape = barShape,
        color = colorScheme.surfaceContainerHigh,
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .pixelBevelBorder(
                borderColor = colorScheme.outlineVariant.copy(alpha = 0.68f),
                highlightColor = Color.Black.copy(alpha = 0.18f),
                shadowColor = Color.White.copy(alpha = 0.1f),
                cornerSize = 8.dp,
                stepSize = 2.dp,
                borderWidth = 1.5.dp
            )
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            PixelIcon(
                icon = PlatterIcon.SEARCH,
                contentDescription = null,
                tint = colorScheme.primary,
                modifier = Modifier.size(18.dp)
            )
            Box(modifier = Modifier.weight(1f)) {
                if (query.isEmpty()) {
                    Text(
                        text = "Search albums, tracks, artists, folders…",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                BasicTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(
                        color = colorScheme.onSurface
                    ),
                    cursorBrush = SolidColor(colorScheme.primary),
                    modifier = Modifier.fillMaxWidth()
                )
            }
            AnimatedVisibility(visible = query.isNotEmpty()) {
                IconButton(
                    onClick = { onQueryChange("") },
                    modifier = Modifier.size(28.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Clear search",
                        tint = colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun CrateFlipperSection(
    albums: List<AlbumCrate>,
    currentAlbumId: Long?,
    isPlaying: Boolean,
    pixelStyle: PixelStyle,
    showAudioBadges: Boolean,
    reducedMotion: Boolean,
    onOpenAlbum: (AlbumCrate) -> Unit,
    onPlayAlbum: (AlbumCrate) -> Unit
) {
    val pagerState = rememberPagerState(pageCount = { albums.size })
    val colorScheme = MaterialTheme.colorScheme

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "FLIP THROUGH CRATES",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp
                ),
                color = colorScheme.onSurfaceVariant
            )
            Text(
                text = "${pagerState.currentPage + 1} / ${albums.size}",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.SemiBold,
                    fontFeatureSettings = "tnum"
                ),
                color = colorScheme.primary
            )
        }

        HorizontalPager(
            state = pagerState,
            contentPadding = PaddingValues(horizontal = 16.dp),
            pageSpacing = 12.dp,
            modifier = Modifier.fillMaxWidth()
        ) { page ->
            val album = albums[page]
            val pageOffset = ((pagerState.currentPage - page) + pagerState.currentPageOffsetFraction)
            val absOffset = abs(pageOffset).coerceIn(0f, 1f)
            CrateFlipperHeroCard(
                album = album,
                isActiveAlbum = album.albumId == currentAlbumId,
                isPlaying = isPlaying,
                pixelStyle = pixelStyle,
                showAudioBadges = showAudioBadges,
                reducedMotion = reducedMotion,
                onOpenAlbum = { onOpenAlbum(album) },
                onPlayAlbum = { onPlayAlbum(album) },
                modifier = Modifier.graphicsLayer {
                    if (!reducedMotion) {
                        val scale = lerp(1f, 0.92f, absOffset)
                        scaleX = scale
                        scaleY = scale
                        rotationY = pageOffset * -10f
                        cameraDistance = 14f * density
                        alpha = lerp(1f, 0.78f, absOffset)
                    }
                }
            )
        }
    }
}

@Composable
private fun FilterChipStrip(
    activeTab: CrateFilterTab,
    onSelectTab: (CrateFilterTab) -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        CrateFilterTab.entries.forEach { tab ->
            val selected = tab == activeTab
            val bg by animateColorAsState(
                targetValue = if (selected) colorScheme.primary else colorScheme.surfaceContainerHigh,
                animationSpec = tween(220),
                label = "filter_bg"
            )
            val fg by animateColorAsState(
                targetValue = if (selected) colorScheme.onPrimary else colorScheme.onSurfaceVariant,
                animationSpec = tween(220),
                label = "filter_fg"
            )
            val chipShape = remember { PixelCornerShape(cornerSize = 6.dp, stepSize = 2.dp) }
            Surface(
                shape = chipShape,
                color = bg,
                modifier = Modifier
                    .clip(chipShape)
                    .pixelBevelBorder(
                        borderColor = if (selected) colorScheme.primary else colorScheme.outlineVariant.copy(alpha = 0.55f),
                        cornerSize = 6.dp,
                        stepSize = 2.dp,
                        borderWidth = 1.dp
                    )
                    .clickable { onSelectTab(tab) }
            ) {
                Text(
                    text = tab.label.uppercase(),
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 9.5.sp,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                    ),
                    color = fg,
                    maxLines = 1,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp)
                )
            }
        }
    }
}

@Composable
private fun TrackCrateRow(
    track: Track,
    accentColor: Color,
    dominantColor: Color,
    isCurrent: Boolean,
    isPlaying: Boolean,
    isFavorite: Boolean,
    pixelStyle: PixelStyle,
    showAudioBadges: Boolean,
    onPlay: () -> Unit,
    onToggleFavorite: () -> Unit,
    onPlayNext: () -> Unit,
    onAddToQueue: () -> Unit,
    onAddToCrate: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colorScheme = MaterialTheme.colorScheme
    var menuExpanded by remember { mutableStateOf(false) }

    val rowShape = remember { PixelCornerShape(cornerSize = 8.dp, stepSize = 2.dp) }
    Surface(
        shape = rowShape,
        color = if (isCurrent) colorScheme.primaryContainer.copy(alpha = 0.50f) else colorScheme.surfaceContainerLow,
        modifier = modifier
            .fillMaxWidth()
            .pixelBevelBorder(
                borderColor = if (isCurrent) colorScheme.primary.copy(alpha = 0.7f) else colorScheme.outlineVariant.copy(alpha = 0.45f),
                cornerSize = 8.dp,
                stepSize = 2.dp,
                borderWidth = 1.dp
            )
            .clip(rowShape)
            .clickable(onClick = onPlay)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 10.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            MiniVinylSleeve(
                track = track,
                accentColor = accentColor,
                dominantColor = dominantColor,
                pixelStyle = pixelStyle,
                size = 48.dp
            )

            Spacer(modifier = Modifier.width(12.dp))

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (isPlaying) {
                        Icon(
                            imageVector = Icons.Rounded.Album,
                            contentDescription = "Playing",
                            tint = colorScheme.primary,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                    Text(
                        text = track.title,
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.SemiBold
                        ),
                        color = if (isCurrent) colorScheme.primary else colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = track.artist,
                        style = MaterialTheme.typography.bodySmall,
                        color = colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (showAudioBadges) {
                        Surface(
                            shape = RoundedCornerShape(5.dp),
                            color = colorScheme.surfaceContainerHighest
                        ) {
                            Text(
                                text = track.codecLabel,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 8.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFeatureSettings = "tnum"
                                ),
                                color = colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                            )
                        }
                    }
                }
            }

            Text(
                text = formatTimecode(track.durationMs),
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFeatureSettings = "tnum"
                ),
                color = colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 6.dp)
            )

            IconButton(onClick = onToggleFavorite, modifier = Modifier.size(34.dp)) {
                PixelIcon(
                    icon = if (isFavorite) PlatterIcon.HEART_FILLED else PlatterIcon.HEART_OUTLINE,
                    contentDescription = "Favorite",
                    tint = if (isFavorite) colorScheme.primary else colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
            }

            Box {
                IconButton(onClick = { menuExpanded = true }, modifier = Modifier.size(34.dp)) {
                    Icon(
                        imageVector = Icons.Rounded.MoreVert,
                        contentDescription = "Track options",
                        tint = colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false }
                ) {
                    DropdownMenuItem(
                        text = { Text("Play Next") },
                        leadingIcon = { Icon(Icons.Rounded.PlayArrow, null) },
                        onClick = {
                            menuExpanded = false
                            onPlayNext()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Add to Queue") },
                        leadingIcon = { Icon(Icons.AutoMirrored.Rounded.QueueMusic, null) },
                        onClick = {
                            menuExpanded = false
                            onAddToQueue()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Add to Crate") },
                        leadingIcon = { Icon(Icons.AutoMirrored.Rounded.PlaylistAdd, null) },
                        onClick = {
                            menuExpanded = false
                            onAddToCrate()
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun ArtistSleeveCard(
    artist: ArtistCrate,
    dominantColor: Color,
    vibrantColor: Color,
    pixelStyle: PixelStyle,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colorScheme = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = colorScheme.surfaceContainerLow,
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Layered sleeve stack look
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1.1f),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize(0.84f)
                        .graphicsLayer {
                            translationX = 10.dp.toPx()
                            translationY = (-6).dp.toPx()
                            rotationZ = 4f
                        }
                        .clip(RoundedCornerShape(14.dp))
                        .background(vibrantColor.copy(alpha = 0.35f))
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize(0.88f)
                        .shadow(6.dp, RoundedCornerShape(14.dp))
                        .clip(RoundedCornerShape(14.dp))
                ) {
                    val sampleTrack = artist.tracks.firstOrNull()
                    PixelAlbumArtwork(
                        artUri = artist.coverArtUri ?: sampleTrack?.displayArtUri,
                        albumId = sampleTrack?.albumId ?: artist.name.hashCode().toLong(),
                        title = artist.name,
                        artist = artist.name,
                        dominantColor = dominantColor,
                        vibrantColor = vibrantColor,
                        pixelStyle = pixelStyle,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Text(
                    text = artist.name,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${artist.albumCount} LP · ${artist.trackCount} tracks",
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun FolderCrateRow(
    folder: FolderCrate,
    onClick: () -> Unit,
    onPlayFolder: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colorScheme = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = colorScheme.surfaceContainerLow,
        modifier = modifier
            .fillMaxWidth()
            .border(
                width = 1.dp,
                color = colorScheme.outlineVariant.copy(alpha = 0.45f),
                shape = RoundedCornerShape(20.dp)
            )
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(colorScheme.secondaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Folder,
                    contentDescription = null,
                    tint = colorScheme.onSecondaryContainer,
                    modifier = Modifier.size(22.dp)
                )
            }

            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = folder.displayName,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${folder.trackCount} track${if (folder.trackCount == 1) "" else "s"} · ${folder.path}",
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            IconButton(onClick = onPlayFolder) {
                Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = "Play folder",
                    tint = colorScheme.primary
                )
            }
        }
    }
}

@Composable
private fun UserCrateCard(
    crate: UserCrate,
    trackCount: Int,
    dominantColor: Color,
    vibrantColor: Color,
    pixelStyle: PixelStyle,
    onClick: () -> Unit,
    onPlay: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colorScheme = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = colorScheme.surfaceContainerLow,
        modifier = modifier
            .fillMaxWidth()
            .border(
                width = 1.dp,
                color = colorScheme.outlineVariant.copy(alpha = 0.45f),
                shape = RoundedCornerShape(22.dp)
            )
            .clip(RoundedCornerShape(22.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(58.dp)
                    .clip(RoundedCornerShape(14.dp))
            ) {
                PixelAlbumArtwork(
                    artUri = crate.coverArtUri,
                    albumId = crate.id,
                    title = crate.name,
                    artist = crate.description,
                    dominantColor = dominantColor,
                    vibrantColor = vibrantColor,
                    pixelStyle = pixelStyle,
                    modifier = Modifier.fillMaxSize()
                )
            }

            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = crate.name,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (crate.description.isNotBlank()) {
                    Text(
                        text = crate.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = "$trackCount track${if (trackCount == 1) "" else "s"}",
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = colorScheme.primary
                )
            }

            IconButton(onClick = onPlay, enabled = trackCount > 0) {
                Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = "Play crate",
                    tint = if (trackCount > 0) colorScheme.primary else colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                )
            }
            IconButton(onClick = onDelete) {
                Icon(
                    imageVector = Icons.Rounded.DeleteOutline,
                    contentDescription = "Delete crate",
                    tint = colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ArtistDetailSheet(
    artist: ArtistCrate,
    albums: List<AlbumCrate>,
    currentTrackId: Long?,
    isPlaying: Boolean,
    pixelStyle: PixelStyle,
    onDismiss: () -> Unit,
    onSelectAlbum: (AlbumCrate) -> Unit,
    onPlayTrack: (Track, Int) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val colorScheme = MaterialTheme.colorScheme
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colorScheme.surfaceContainerLow
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item(key = "artist_hdr") {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = artist.name,
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                        color = colorScheme.onSurface
                    )
                    Text(
                        text = "${artist.albumCount} album${if (artist.albumCount == 1) "" else "s"} · ${artist.trackCount} tracks",
                        style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                        color = colorScheme.onSurfaceVariant
                    )
                }
            }
            if (albums.isNotEmpty()) {
                item(key = "artist_albums") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        albums.forEach { album ->
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = colorScheme.surfaceContainer,
                                modifier = Modifier
                                    .width(128.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .clickable { onSelectAlbum(album) }
                            ) {
                                Column(
                                    modifier = Modifier.padding(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .aspectRatio(1f)
                                            .clip(RoundedCornerShape(10.dp))
                                    ) {
                                        PixelAlbumArtwork(
                                            artUri = album.displayArtUri,
                                            albumId = album.albumId,
                                            title = album.title,
                                            artist = album.artist,
                                            dominantColor = album.dominantColorArgb?.let { Color(it) } ?: colorScheme.primaryContainer,
                                            vibrantColor = album.vibrantColorArgb?.let { Color(it) } ?: colorScheme.primary,
                                            pixelStyle = pixelStyle,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    }
                                    Text(
                                        text = album.title,
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }
            itemsIndexed(artist.tracks, key = { _, t -> "at_${t.id}" }) { idx, track ->
                val isCurr = track.id == currentTrackId
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (isCurr) colorScheme.primaryContainer.copy(alpha = 0.5f) else colorScheme.surfaceContainer,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { onPlayTrack(track, idx) }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = track.title,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = if (isCurr) colorScheme.primary else colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = track.album,
                                style = MaterialTheme.typography.labelSmall,
                                color = colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (isCurr && isPlaying) {
                            Icon(Icons.Rounded.Album, null, tint = colorScheme.primary, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                        }
                        Text(
                            text = formatTimecode(track.durationMs),
                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                            color = colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun UserCrateDetailSheet(
    crate: UserCrate,
    tracks: List<Track>,
    currentTrackId: Long?,
    isPlaying: Boolean,
    onDismiss: () -> Unit,
    onPlayTrack: (Track, Int) -> Unit,
    onRemoveTrack: (Long) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val colorScheme = MaterialTheme.colorScheme
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colorScheme.surfaceContainerLow
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item(key = "uc_hdr") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = crate.name,
                            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                            color = colorScheme.onSurface
                        )
                        if (crate.description.isNotBlank()) {
                            Text(
                                text = crate.description,
                                style = MaterialTheme.typography.bodySmall,
                                color = colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Button(
                        onClick = { tracks.firstOrNull()?.let { onPlayTrack(it, 0) } },
                        enabled = tracks.isNotEmpty(),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(Icons.Rounded.PlayArrow, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Play")
                    }
                }
            }

            if (tracks.isEmpty()) {
                item(key = "uc_empty") {
                    Text(
                        text = "This crate is empty. Open any track menu or album sheet to slip records in.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 20.dp)
                    )
                }
            } else {
                itemsIndexed(tracks, key = { _, t -> "uc_${t.id}" }) { idx, track ->
                    val isCurr = track.id == currentTrackId
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (isCurr) colorScheme.primaryContainer.copy(alpha = 0.5f) else colorScheme.surfaceContainer,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { onPlayTrack(track, idx) }
                    ) {
                        Row(
                            modifier = Modifier.padding(start = 14.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = track.title,
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = if (isCurr) colorScheme.primary else colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${track.artist} · ${formatTimecode(track.durationMs)}",
                                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                    color = colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (isCurr && isPlaying) {
                                Icon(Icons.Rounded.Album, null, tint = colorScheme.primary, modifier = Modifier.size(18.dp))
                            }
                            IconButton(onClick = { onRemoveTrack(track.id) }) {
                                Icon(
                                    imageVector = Icons.Rounded.RemoveCircleOutline,
                                    contentDescription = "Remove from crate",
                                    tint = colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(19.dp)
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
private fun EmptyLibraryCard(
    onRescan: () -> Unit,
    onLoadDemoCrates: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colorScheme = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(28.dp),
        color = colorScheme.surfaceContainerLow,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.LibraryMusic,
                contentDescription = null,
                tint = colorScheme.primary,
                modifier = Modifier.size(44.dp)
            )
            Text(
                text = "No local records found yet",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                textAlign = TextAlign.Center
            )
            Text(
                text = "Drop FLAC, WAV, or MP3 files into your Music folder, or spin the built-in demo vinyl crates right now.",
                style = MaterialTheme.typography.bodyMedium,
                color = colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                FilledTonalButton(onClick = onRescan, shape = RoundedCornerShape(14.dp)) {
                    Text("Rescan")
                }
                Button(onClick = onLoadDemoCrates, shape = RoundedCornerShape(14.dp)) {
                    Text("Spin Demo Crates")
                }
            }
        }
    }
}

@Composable
private fun NoSearchResultsCard(label: String) {
    val colorScheme = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = colorScheme.surfaceContainerLow,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(24.dp)
        )
    }
}
