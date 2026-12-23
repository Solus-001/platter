package dev.platter.vinyl.ui.navigation

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.platter.vinyl.model.EqState
import dev.platter.vinyl.model.LibraryState
import dev.platter.vinyl.model.ListeningStatsState
import dev.platter.vinyl.model.PlaybackState
import dev.platter.vinyl.model.PlatterActions
import dev.platter.vinyl.model.TurntableSettings
import dev.platter.vinyl.ui.audiolab.AudioLabScreen
import dev.platter.vinyl.ui.crates.ArtistPlaylistsSheet
import dev.platter.vinyl.ui.crates.CratesScreen
import dev.platter.vinyl.ui.stats.StatsScreen
import dev.platter.vinyl.ui.studio.StudioScreen
import dev.platter.vinyl.ui.theme.PixelCornerShape
import dev.platter.vinyl.ui.theme.PixelIcon
import dev.platter.vinyl.ui.theme.PlatterIcon
import dev.platter.vinyl.ui.theme.PlatterTheme
import dev.platter.vinyl.ui.theme.pixelBackdropDither
import dev.platter.vinyl.ui.theme.pixelBevelBorder
import dev.platter.vinyl.ui.turntable.MiniTurntableBar
import dev.platter.vinyl.ui.turntable.QueueBottomSheet
import dev.platter.vinyl.ui.turntable.TurntableDeckScreen
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

private enum class PlatterDestination(
    val label: String,
    val icon: PlatterIcon
) {
    CRATES("Crates", PlatterIcon.CRATES),
    STATS("Stats", PlatterIcon.STATS),
    AUDIO_LAB("Lab", PlatterIcon.AUDIO_LAB),
    STUDIO("Studio", PlatterIcon.STUDIO)
}

@Composable
fun PlatterAppRoot(
    playbackState: PlaybackState,
    libraryState: LibraryState,
    settings: TurntableSettings,
    eqState: EqState,
    actions: PlatterActions,
    onRequestAudioPermission: () -> Unit = {},
    listeningStats: ListeningStatsState = ListeningStatsState(),
    playbackPositionMs: StateFlow<Long>? = null
) {
    PlatterTheme(
        settings = settings,
        artworkSeedColorArgb = playbackState.activeArtworkSeedColorArgb
    ) {
        val colorScheme = MaterialTheme.colorScheme
        val haptics = LocalHapticFeedback.current
        val snackbarHostState = remember { SnackbarHostState() }
        val scope = rememberCoroutineScope()

        var currentDestination by remember { mutableStateOf(PlatterDestination.CRATES) }
        var isDeckExpanded by remember { mutableStateOf(false) }
        var showQueueSheet by remember { mutableStateOf(false) }
        var showArtistSheet by remember { mutableStateOf(false) }

        val notify: (String) -> Unit = remember(scope, snackbarHostState) {
            { message ->
                scope.launch {
                    snackbarHostState.currentSnackbarData?.dismiss()
                    snackbarHostState.showSnackbar(message)
                }
            }
        }

        BackHandler(enabled = isDeckExpanded) {
            isDeckExpanded = false
        }

        val hasMiniPlayer = playbackState.currentTrack != null
        val listBottomPadding = if (hasMiniPlayer) 188.dp else 108.dp

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(colorScheme.background)
                .pixelBackdropDither(
                    tint = colorScheme.onBackground,
                    alpha = 0.032f,
                    pixelSize = 2.dp
                )
        ) {
            // Primary 4-tab shell (insulated from rapid playbackPositionMs ticks)
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
            ) {
                AnimatedContent(
                    targetState = currentDestination,
                    transitionSpec = {
                        if (settings.reducedMotion) {
                            fadeIn(tween(150)) togetherWith fadeOut(tween(150))
                        } else {
                            (fadeIn(tween(240)) + slideInVertically(tween(240)) { it / 32 }) togetherWith
                                fadeOut(tween(160))
                        }
                    },
                    label = "platter_tab_content"
                ) { destination ->
                    when (destination) {
                        PlatterDestination.CRATES -> CratesScreen(
                            libraryState = libraryState,
                            playbackState = playbackState,
                            settings = settings,
                            actions = actions,
                            onRequestAudioPermission = onRequestAudioPermission,
                            onOpenDeck = { isDeckExpanded = true },
                            onNotify = notify,
                            bottomContentPadding = listBottomPadding
                        )

                        PlatterDestination.STATS -> StatsScreen(
                            stats = listeningStats,
                            libraryTracks = libraryState.tracks,
                            settings = settings,
                            actions = actions,
                            onOpenDeck = { isDeckExpanded = true },
                            bottomContentPadding = listBottomPadding
                        )

                        PlatterDestination.AUDIO_LAB -> AudioLabScreen(
                            playbackState = playbackState,
                            eqState = eqState,
                            settings = settings,
                            actions = actions,
                            bottomContentPadding = listBottomPadding
                        )

                        PlatterDestination.STUDIO -> StudioScreen(
                            settings = settings,
                            playbackState = playbackState,
                            actions = actions,
                            bottomContentPadding = listBottomPadding
                        )
                    }
                }
            }

            // Floating SnackbarHost + MiniTurntableBar + Fine-Grained Pixel 4-Tab Nav Dock
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                SnackbarHost(
                    hostState = snackbarHostState,
                    modifier = Modifier.fillMaxWidth()
                )

                AnimatedVisibility(
                    visible = hasMiniPlayer,
                    enter = if (settings.reducedMotion) {
                        fadeIn(tween(180))
                    } else {
                        fadeIn(tween(240)) + slideInVertically(
                            spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMediumLow)
                        ) { it / 2 }
                    },
                    exit = fadeOut(tween(160)) + slideOutVertically(tween(160)) { it / 2 }
                ) {
                    MiniTurntableBar(
                        playbackState = playbackState,
                        settings = settings,
                        onExpand = {
                            if (settings.hapticsEnabled) {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                            isDeckExpanded = true
                        },
                        onPlayPause = actions.onPlayPause,
                        onNext = actions.onPlayNext,
                        positionMsFlow = playbackPositionMs
                    )
                }

                FloatingPixelNavBar(
                    current = currentDestination,
                    onSelect = { destination ->
                        if (destination != currentDestination && settings.hapticsEnabled) {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                        currentDestination = destination
                    }
                )
            }

            // Full-screen spring-expanded Turntable Deck
            AnimatedVisibility(
                visible = isDeckExpanded,
                enter = if (settings.reducedMotion) {
                    fadeIn(tween(200))
                } else {
                    slideInVertically(
                        animationSpec = spring<IntOffset>(
                            dampingRatio = 0.86f,
                            stiffness = Spring.StiffnessMediumLow
                        ),
                        initialOffsetY = { it }
                    ) + scaleIn(
                        initialScale = 0.96f,
                        animationSpec = tween(280)
                    ) + fadeIn(tween(180))
                },
                exit = if (settings.reducedMotion) {
                    fadeOut(tween(180))
                } else {
                    slideOutVertically(
                        animationSpec = tween(240),
                        targetOffsetY = { it }
                    ) + scaleOut(
                        targetScale = 0.97f,
                        animationSpec = tween(220)
                    ) + fadeOut(tween(180))
                },
                modifier = Modifier.fillMaxSize()
            ) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = colorScheme.background
                ) {
                    TurntableDeckScreen(
                        playbackState = playbackState,
                        settings = settings,
                        onCollapse = { isDeckExpanded = false },
                        onOpenQueue = { showQueueSheet = true },
                        onOpenArtistPlaylists = {
                            if (playbackState.currentTrack != null) {
                                showArtistSheet = true
                            }
                        },
                        actions = actions,
                        positionMsFlow = playbackPositionMs
                    )
                }
            }

            // Queue ModalBottomSheet overlay
            if (showQueueSheet) {
                QueueBottomSheet(
                    playbackState = playbackState,
                    settings = settings,
                    onDismiss = { showQueueSheet = false },
                    actions = actions
                )
            }

            // Artist Playlists Sheet (opened by tapping Track Title or Artist on Vinyl Deck)
            if (showArtistSheet) {
                val activeTrack = playbackState.currentTrack
                if (activeTrack != null && activeTrack.artist.isNotBlank()) {
                    ArtistPlaylistsSheet(
                        artistName = activeTrack.artist,
                        allTracks = libraryState.tracks,
                        allAlbums = libraryState.albums,
                        allUserCrates = libraryState.userCrates,
                        currentTrackId = activeTrack.id,
                        isPlaying = playbackState.isPlaying,
                        pixelStyle = settings.pixelStyle,
                        onDismiss = { showArtistSheet = false },
                        onPlayOrdered = { tracks, startIndex ->
                            actions.onPlayOrdered(tracks, startIndex)
                            isDeckExpanded = true
                        },
                        onPlayShuffled = { tracks ->
                            actions.onPlayShuffled(tracks)
                            isDeckExpanded = true
                        }
                    )
                } else {
                    showArtistSheet = false
                }
            }
        }
    }
}

@Composable
private fun FloatingPixelNavBar(
    current: PlatterDestination,
    onSelect: (PlatterDestination) -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    val barShape = remember { PixelCornerShape(cornerSize = 10.dp, stepSize = 2.dp) }
    val itemShape = remember { PixelCornerShape(cornerSize = 8.dp, stepSize = 2.dp) }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(
                elevation = 16.dp,
                shape = barShape,
                ambientColor = Color.Black.copy(alpha = 0.35f),
                spotColor = Color.Black.copy(alpha = 0.42f)
            )
            .clip(barShape)
            .background(colorScheme.surfaceContainerHigh.copy(alpha = 0.96f))
            .pixelBevelBorder(
                borderColor = colorScheme.outlineVariant.copy(alpha = 0.78f),
                highlightColor = Color.White.copy(alpha = 0.18f),
                shadowColor = Color.Black.copy(alpha = 0.36f),
                cornerSize = 10.dp,
                stepSize = 2.dp,
                borderWidth = 1.5.dp
            )
            .padding(horizontal = 6.dp, vertical = 6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            PlatterDestination.entries.forEach { destination ->
                val selected = destination == current
                val indicatorBg by animateColorAsState(
                    targetValue = if (selected) colorScheme.primaryContainer else Color.Transparent,
                    animationSpec = tween(200),
                    label = "nav_pill_bg"
                )
                val tint by animateColorAsState(
                    targetValue = if (selected) colorScheme.onPrimaryContainer else colorScheme.onSurfaceVariant,
                    animationSpec = tween(200),
                    label = "nav_pill_fg"
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(itemShape)
                        .background(indicatorBg)
                        .then(
                            if (selected) {
                                Modifier.pixelBevelBorder(
                                    borderColor = colorScheme.primary.copy(alpha = 0.5f),
                                    highlightColor = Color.White.copy(alpha = 0.22f),
                                    shadowColor = Color.Black.copy(alpha = 0.2f),
                                    cornerSize = 8.dp,
                                    stepSize = 2.dp,
                                    borderWidth = 1.dp
                                )
                            } else {
                                Modifier
                            }
                        )
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = { onSelect(destination) }
                        )
                        .padding(vertical = 7.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        PixelIcon(
                            icon = destination.icon,
                            contentDescription = destination.label,
                            tint = tint,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = destination.label.uppercase(),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 8.5.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
                            ),
                            color = tint,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}
