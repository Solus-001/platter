package dev.platter.vinyl.ui.turntable

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode as AnimRepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.platter.vinyl.model.PlatterActions
import dev.platter.vinyl.model.PlaybackState
import dev.platter.vinyl.model.RepeatMode
import dev.platter.vinyl.model.RpmSpeed
import dev.platter.vinyl.model.TurntableSettings
import dev.platter.vinyl.ui.theme.ExactPixelCornerShape
import dev.platter.vinyl.ui.theme.HiResBadge
import dev.platter.vinyl.ui.theme.PixelIcon
import dev.platter.vinyl.ui.theme.PlatterIcon
import dev.platter.vinyl.ui.theme.PlatterInstrumentTagStyle
import dev.platter.vinyl.ui.theme.PlatterShapes
import dev.platter.vinyl.ui.theme.PlatterTabularNumberStyle
import dev.platter.vinyl.ui.theme.PlatterTheme
import dev.platter.vinyl.ui.theme.formatDuration
import dev.platter.vinyl.ui.theme.pixelBackdropDither
import dev.platter.vinyl.ui.theme.pixelBevelBorder
import kotlinx.coroutines.flow.StateFlow
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Flagship full-screen interactive Vinyl Turntable Deck built in **Fine-Grained 32-bit HD
 * Pixel Art** powered by iconic **Ghostty Terminal palettes** (Catppuccin Mocha/Latte,
 * Gruvbox, Tokyo Night, Rosé Pine, Kanagawa, Nord, Everforest, Dracula) plus optional
 * Album Art Adaptive mode!
 */
@Composable
fun TurntableDeckScreen(
    playbackState: PlaybackState,
    settings: TurntableSettings,
    onCollapse: () -> Unit,
    onOpenQueue: () -> Unit,
    actions: PlatterActions,
    modifier: Modifier = Modifier,
    initialFlipped: Boolean = false,
    positionMsFlow: StateFlow<Long>? = null,
    onOpenArtistPlaylists: () -> Unit = {}
) {
    val track = playbackState.currentTrack
    val colorScheme = MaterialTheme.colorScheme
    val ext = PlatterTheme.extendedColors
    val isDark = PlatterTheme.isDark
    val haptics = LocalHapticFeedback.current
    val density = LocalDensity.current

    var isFlipped by remember(initialFlipped) { mutableStateOf(initialFlipped) }
    var showSleepMenu by remember { mutableStateOf(false) }
    var pullDownOffsetPx by remember { mutableFloatStateOf(0f) }
    val animatedPullOffset by animateFloatAsState(
        targetValue = pullDownOffsetPx,
        animationSpec = spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow),
        label = "deckPullDown"
    )
    val gestureThresholdPx = with(density) { 80.dp.toPx() }

    val flipRotation by animateFloatAsState(
        targetValue = if (isFlipped) 180f else 0f,
        animationSpec = if (settings.reducedMotion) {
            spring(stiffness = Spring.StiffnessHigh)
        } else {
            spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessLow)
        },
        label = "sleeveFlip"
    )

    val playButtonCorner by animateDpAsState(
        targetValue = if (playbackState.isPlaying) 12.dp else 22.dp,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessLow
        ),
        label = "heroPlayCorner"
    )

    val favScale by animateFloatAsState(
        targetValue = if (track?.isFavorite == true) 1.14f else 1.0f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "favBounce"
    )

    val topBtnShape = remember { ExactPixelCornerShape(cornerSize = 8.dp, stepSize = 2.dp) }
    val pillShape = remember { ExactPixelCornerShape(cornerSize = 10.dp, stepSize = 2.dp) }
    val tagShape = remember { ExactPixelCornerShape(cornerSize = 6.dp, stepSize = 2.dp) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colorScheme.background)
            .pixelBackdropDither(
                tint = colorScheme.primary,
                alpha = if (isDark) 0.055f else 0.04f,
                pixelSize = 2.dp
            )
    ) {
        // Cached dual-lobe ambient terminal glow behind the turntable plinth (zero blur, zero alloc!)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .drawWithCache {
                    val primaryGlow = Brush.radialGradient(
                        colors = listOf(
                            colorScheme.primary.copy(alpha = if (isDark) 0.22f else 0.14f),
                            colorScheme.primaryContainer.copy(alpha = if (isDark) 0.10f else 0.08f),
                            Color.Transparent
                        ),
                        center = Offset(size.width * 0.44f, size.height * 0.34f),
                        radius = size.width * 0.85f
                    )
                    val tertiaryGlow = Brush.radialGradient(
                        colors = listOf(
                            colorScheme.tertiary.copy(alpha = if (isDark) 0.12f else 0.09f),
                            Color.Transparent
                        ),
                        center = Offset(size.width * 0.82f, size.height * 0.48f),
                        radius = size.width * 0.62f
                    )
                    onDrawBehind {
                        drawRect(brush = primaryGlow)
                        drawRect(brush = tertiaryGlow)
                    }
                }
        )

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .graphicsLayer {
                    translationY = animatedPullOffset
                }
                .pointerInput(gestureThresholdPx, settings.hapticsEnabled) {
                    var startX = 0f
                    var startY = 0f
                    var totalDragY = 0f
                    detectVerticalDragGestures(
                        onDragStart = { offset ->
                            startX = offset.x
                            startY = offset.y
                            totalDragY = 0f
                        },
                        onDragCancel = {
                            totalDragY = 0f
                            pullDownOffsetPx = 0f
                        },
                        onDragEnd = {
                            val gesture = TurntableMath.classifyDeckVerticalGesture(
                                startX = startX,
                                startY = startY,
                                viewportWidth = size.width.toFloat(),
                                viewportHeight = size.height.toFloat(),
                                totalDragY = totalDragY,
                                thresholdPx = gestureThresholdPx
                            )
                            pullDownOffsetPx = 0f
                            when (gesture) {
                                DeckVerticalGesture.CLOSE_PLAYER -> {
                                    if (settings.hapticsEnabled) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onCollapse()
                                }
                                DeckVerticalGesture.OPEN_QUEUE -> {
                                    if (settings.hapticsEnabled) haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    onOpenQueue()
                                }
                                DeckVerticalGesture.SHOW_LYRICS -> {
                                    if (settings.hapticsEnabled) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    isFlipped = true
                                }
                                DeckVerticalGesture.NONE -> Unit
                            }
                            totalDragY = 0f
                        },
                        onVerticalDrag = { _, dragAmount ->
                            totalDragY += dragAmount
                            pullDownOffsetPx = totalDragY.coerceIn(0f, 160f) * 0.45f
                        }
                    )
                }
        ) {
            val useProportionalLayout = maxHeight >= 780.dp
            val deckModifier = if (useProportionalLayout) {
                Modifier.fillMaxSize().padding(horizontal = 16.dp)
            } else {
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)
            }

            Column(
                modifier = deckModifier,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Spacer(Modifier.height(10.dp))

                // 1. Fine-Grained Pixel Top Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    PixelTopIconButton(
                        icon = PlatterIcon.CHEVRON_DOWN,
                        contentDescription = "Collapse deck",
                        active = false,
                        shape = topBtnShape,
                        onClick = onCollapse
                    )

                    // Active terminal theme / mode tag
                    Box(
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .padding(horizontal = 8.dp)
                            .clip(tagShape)
                            .background(colorScheme.surfaceContainerHigh.copy(alpha = 0.88f))
                            .pixelBevelBorder(
                                borderColor = colorScheme.outline.copy(alpha = 0.65f),
                                highlightColor = ext.pixelHighlight,
                                shadowColor = Color.Black.copy(alpha = 0.25f),
                                cornerSize = 6.dp,
                                stepSize = 2.dp,
                                borderWidth = 1.dp
                            )
                            .padding(horizontal = 12.dp, vertical = 7.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(7.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .background(
                                        color = if (playbackState.isPlaying) ext.strobeDot else colorScheme.onSurfaceVariant
                                    )
                            )
                            Text(
                                text = if (isFlipped) "SLEEVE · LYRICS" else "NOW SPINNING",
                                style = PlatterInstrumentTagStyle,
                                color = colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PixelTopIconButton(
                            icon = if (isFlipped) PlatterIcon.VINYL else PlatterIcon.LYRICS,
                            contentDescription = if (isFlipped) "Flip to turntable deck" else "Flip sleeve for lyrics",
                            active = isFlipped,
                            shape = topBtnShape,
                            onClick = {
                                if (settings.hapticsEnabled) {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                                isFlipped = !isFlipped
                            }
                        )
                        PixelTopIconButton(
                            icon = PlatterIcon.QUEUE,
                            contentDescription = "Open queue",
                            active = false,
                            shape = topBtnShape,
                            onClick = onOpenQueue
                        )
                    }
                }

                if (useProportionalLayout) Spacer(Modifier.weight(0.55f)) else Spacer(Modifier.height(14.dp))

                // 2. Hero Flip Container: High-Bit Pixel Turntable Plinth <-> LP Sleeve Back
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 440.dp)
                        .graphicsLayer {
                            rotationY = flipRotation
                            cameraDistance = 14f * density.density
                        },
                    contentAlignment = Alignment.Center
                ) {
                    if (flipRotation <= 90f) {
                        VinylPlatterCanvas(
                            track = track,
                            isPlaying = playbackState.isPlaying,
                            progress = playbackState.progress,
                            durationMs = playbackState.durationMs,
                            rpmSpeed = playbackState.rpmSpeed,
                            pitchPercent = playbackState.pitchPercent,
                            vinylMaterial = settings.vinylMaterial,
                            plinthStyle = settings.plinthStyle,
                            pixelStyle = settings.pixelStyle,
                            showStrobeDots = settings.showStrobeDots,
                            hapticsEnabled = settings.hapticsEnabled,
                            reducedMotion = settings.reducedMotion,
                            positionMsFlow = positionMsFlow,
                            onScratchStart = actions.onScratchStart,
                            onScratchDelta = actions.onScratchDelta,
                            onScratchEnd = actions.onScratchEnd,
                            onDropToFraction = { fraction ->
                                actions.onSeekTo((fraction * playbackState.durationMs).toLong())
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(404.dp)
                                .graphicsLayer { rotationY = 180f }
                        ) {
                            SleeveBackSheet(
                                playbackState = playbackState,
                                settings = settings,
                                onSeekTo = actions.onSeekTo,
                                positionMsFlow = positionMsFlow,
                                onFetchLyrics = actions.onFetchLyricsForCurrentTrack,
                                onOpenArtistPlaylists = onOpenArtistPlaylists
                            )
                        }
                    }
                }

                if (useProportionalLayout) Spacer(Modifier.weight(0.8f)) else Spacer(Modifier.height(20.dp))

                // 3. Track Title, Artist, Badges & Pixel-Stepped Wavy Groove Scrubber
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp)
                ) {
                    var horizontalSwipeAccum by remember { mutableFloatStateOf(0f) }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .pointerInput(Unit) {
                                detectHorizontalDragGestures(
                                    onDragStart = { horizontalSwipeAccum = 0f },
                                    onDragEnd = {
                                        if (horizontalSwipeAccum < -90f) actions.onPlayNext()
                                        else if (horizontalSwipeAccum > 90f) actions.onPlayPrevious()
                                    },
                                    onHorizontalDrag = { _, dragAmount -> horizontalSwipeAccum += dragAmount }
                                )
                            },
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clip(PlatterShapes.small)
                                .clickable(enabled = track != null) {
                                    if (settings.hapticsEnabled) {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    }
                                    onOpenArtistPlaylists()
                                }
                                .padding(end = 6.dp, top = 2.dp, bottom = 2.dp)
                        ) {
                            Text(
                                text = track?.title ?: "Drop a record on the platter",
                                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                                color = colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.basicMarquee(iterations = Int.MAX_VALUE)
                            )
                            Spacer(Modifier.height(3.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = if (track != null) "${track.artist} — ${track.album}" else "Local library ready",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                if (track != null) {
                                    PixelIcon(
                                        icon = PlatterIcon.CHEVRON_RIGHT,
                                        contentDescription = "Open artist playlists",
                                        tint = colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                                        modifier = Modifier.size(12.dp)
                                    )
                                }
                            }
                        }
                        if (track != null) {
                            Box(
                                modifier = Modifier
                                    .size(42.dp)
                                    .scale(favScale)
                                    .clip(topBtnShape)
                                    .background(
                                        if (track.isFavorite) colorScheme.primaryContainer else Color.Transparent
                                    )
                                    .clickable {
                                        if (settings.hapticsEnabled) {
                                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        }
                                        actions.onToggleFavorite(track.id)
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                PixelIcon(
                                    icon = if (track.isFavorite) PlatterIcon.HEART_FILLED else PlatterIcon.HEART_OUTLINE,
                                    contentDescription = if (track.isFavorite) "Remove favorite" else "Favorite track",
                                    tint = if (track.isFavorite) colorScheme.primary else colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(10.dp))

                    // Audio Format + Pixel Mode + Pitch Badges
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (track != null && settings.showAudioBadges) {
                            HiResBadge(track = track)
                        }
                        Box(
                            modifier = Modifier
                                .clip(tagShape)
                                .background(colorScheme.surfaceContainerHigh)
                                .pixelBevelBorder(
                                    borderColor = colorScheme.outline.copy(alpha = 0.55f),
                                    highlightColor = ext.pixelHighlight,
                                    shadowColor = Color.Black.copy(alpha = 0.22f),
                                    cornerSize = 6.dp,
                                    stepSize = 2.dp,
                                    borderWidth = 1.dp
                                )
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = settings.pixelStyle.displayName.uppercase(Locale.ROOT),
                                style = PlatterInstrumentTagStyle.copy(fontSize = 8.sp),
                                color = colorScheme.onSurfaceVariant
                            )
                        }
                        if (abs(playbackState.pitchPercent) >= 0.05f) {
                            val sign = if (playbackState.pitchPercent > 0f) "+" else ""
                            Box(
                                modifier = Modifier
                                    .clip(tagShape)
                                    .background(colorScheme.tertiaryContainer)
                                    .pixelBevelBorder(
                                        borderColor = colorScheme.tertiary.copy(alpha = 0.55f),
                                        highlightColor = ext.pixelHighlight,
                                        cornerSize = 6.dp,
                                        stepSize = 2.dp,
                                        borderWidth = 1.dp
                                    )
                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                            ) {
                                Text(
                                    text = String.format(Locale.ROOT, "%s%.1f%%", sign, playbackState.pitchPercent),
                                    style = PlatterInstrumentTagStyle.copy(fontSize = 8.sp),
                                    color = colorScheme.onTertiaryContainer
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(18.dp))

                    // Isolated leaf pixel-stepped wavy scrubber + Silkscreen timestamps
                    DeckProgressSection(
                        fallbackPositionMs = playbackState.positionMs,
                        durationMs = playbackState.durationMs,
                        isPlaying = playbackState.isPlaying,
                        reducedMotion = settings.reducedMotion,
                        positionMsFlow = positionMsFlow,
                        onScrubPreview = actions.onScrubPreview,
                        onSeekTo = actions.onSeekTo
                    )
                }

                if (useProportionalLayout) Spacer(Modifier.weight(0.75f)) else Spacer(Modifier.height(20.dp))

                // 4. Stepped Pixel Transport Controls (Morphing Play/Pause Squircle!)
                val heroShape = remember(playButtonCorner) {
                    ExactPixelCornerShape(cornerSize = playButtonCorner, stepSize = 2.dp)
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(24.dp, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        onClick = {
                            if (settings.hapticsEnabled) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            actions.onPlayPrevious()
                        },
                        shape = PlatterShapes.large,
                        color = colorScheme.surfaceContainerHighest,
                        contentColor = colorScheme.onSurface,
                        modifier = Modifier
                            .size(64.dp)
                            .clip(PlatterShapes.large)
                            .pixelBevelBorder(
                                borderColor = colorScheme.outline.copy(alpha = 0.72f),
                                highlightColor = ext.pixelHighlight,
                                shadowColor = Color.Black.copy(alpha = 0.35f),
                                cornerSize = 14.dp,
                                stepSize = 2.dp,
                                borderWidth = 1.5.dp
                            )
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            PixelIcon(
                                icon = PlatterIcon.SKIP_PREV,
                                contentDescription = "Previous track",
                                tint = colorScheme.onSurface,
                                modifier = Modifier.size(28.dp)
                            )
                        }
                    }

                    Surface(
                        onClick = {
                            if (settings.hapticsEnabled) haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            actions.onPlayPause()
                        },
                        shape = heroShape,
                        color = colorScheme.primary,
                        contentColor = colorScheme.onPrimary,
                        shadowElevation = 8.dp,
                        modifier = Modifier
                            .size(width = 92.dp, height = 84.dp)
                            .clip(heroShape)
                            .pixelBevelBorder(
                                borderColor = colorScheme.onPrimary.copy(alpha = 0.25f),
                                highlightColor = Color.White.copy(alpha = 0.38f),
                                shadowColor = Color.Black.copy(alpha = 0.38f),
                                cornerSize = playButtonCorner,
                                stepSize = 2.dp,
                                borderWidth = 2.dp
                            )
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            PixelIcon(
                                icon = if (playbackState.isPlaying) PlatterIcon.PAUSE else PlatterIcon.PLAY,
                                contentDescription = if (playbackState.isPlaying) "Pause" else "Play",
                                tint = colorScheme.onPrimary,
                                modifier = Modifier.size(34.dp)
                            )
                        }
                    }

                    Surface(
                        onClick = {
                            if (settings.hapticsEnabled) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            actions.onPlayNext()
                        },
                        shape = PlatterShapes.large,
                        color = colorScheme.surfaceContainerHighest,
                        contentColor = colorScheme.onSurface,
                        modifier = Modifier
                            .size(64.dp)
                            .clip(PlatterShapes.large)
                            .pixelBevelBorder(
                                borderColor = colorScheme.outline.copy(alpha = 0.72f),
                                highlightColor = ext.pixelHighlight,
                                shadowColor = Color.Black.copy(alpha = 0.35f),
                                cornerSize = 14.dp,
                                stepSize = 2.dp,
                                borderWidth = 1.5.dp
                            )
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            PixelIcon(
                                icon = PlatterIcon.SKIP_NEXT,
                                contentDescription = "Next track",
                                tint = colorScheme.onSurface,
                                modifier = Modifier.size(28.dp)
                            )
                        }
                    }
                }

                if (useProportionalLayout) Spacer(Modifier.weight(0.9f)) else Spacer(Modifier.height(22.dp))

                // 5. Connected Stepped-Pixel Utility Bar anchored cleanly above bottom safe inset
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(pillShape)
                        .background(colorScheme.surfaceContainerHigh.copy(alpha = 0.94f))
                        .pixelBevelBorder(
                            borderColor = colorScheme.outline.copy(alpha = 0.72f),
                            highlightColor = ext.pixelHighlight,
                            shadowColor = Color.Black.copy(alpha = 0.35f),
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
                        val is45 = playbackState.rpmSpeed == RpmSpeed.RPM_45
                        ConnectedTextToggle(
                            label = if (is45) "45" else "33⅓",
                            active = is45,
                            onClick = {
                                actions.onSetRpmSpeed(if (is45) RpmSpeed.RPM_33 else RpmSpeed.RPM_45)
                            },
                            modifier = Modifier.weight(1.15f)
                        )
                        ConnectedPixelIconToggle(
                            icon = PlatterIcon.CRACKLE,
                            contentDescription = "Toggle vinyl crackle warmth",
                            active = settings.vinylCrackleEnabled,
                            onClick = { actions.onSetVinylCrackleEnabled(!settings.vinylCrackleEnabled) },
                            modifier = Modifier.weight(1f)
                        )
                        ConnectedPixelIconToggle(
                            icon = PlatterIcon.SHUFFLE,
                            contentDescription = "Toggle shuffle",
                            active = playbackState.shuffleEnabled,
                            onClick = actions.onToggleShuffle,
                            modifier = Modifier.weight(1f)
                        )
                        ConnectedPixelIconToggle(
                            icon = if (playbackState.repeatMode == RepeatMode.ONE) PlatterIcon.REPEAT_ONE else PlatterIcon.REPEAT,
                            contentDescription = "Cycle repeat mode",
                            active = playbackState.repeatMode != RepeatMode.OFF,
                            onClick = actions.onCycleRepeatMode,
                            modifier = Modifier.weight(1f)
                        )
                        Box(modifier = Modifier.weight(1f)) {
                            ConnectedPixelIconToggle(
                                icon = PlatterIcon.MOON,
                                contentDescription = "Sleep timer",
                                active = playbackState.sleepTimerRemainingMs != null,
                                onClick = { showSleepMenu = true },
                                modifier = Modifier.fillMaxWidth()
                            )
                            DropdownMenu(
                                expanded = showSleepMenu,
                                onDismissRequest = { showSleepMenu = false }
                            ) {
                                listOf(null to "Off", 15 to "15 min", 30 to "30 min", 45 to "45 min", 60 to "60 min").forEach { (mins, label) ->
                                    DropdownMenuItem(
                                        text = { Text(label) },
                                        onClick = {
                                            showSleepMenu = false
                                            actions.onSetSleepTimer(mins)
                                        }
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(18.dp))
            }
        }
    }
}

@Composable
private fun PixelTopIconButton(
    icon: PlatterIcon,
    contentDescription: String,
    active: Boolean,
    shape: ExactPixelCornerShape,
    onClick: () -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    val ext = PlatterTheme.extendedColors
    Box(
        modifier = Modifier
            .size(42.dp)
            .clip(shape)
            .background(if (active) colorScheme.primary else colorScheme.surfaceContainerHigh.copy(alpha = 0.88f))
            .pixelBevelBorder(
                borderColor = if (active) colorScheme.primary else colorScheme.outline.copy(alpha = 0.65f),
                highlightColor = ext.pixelHighlight,
                shadowColor = Color.Black.copy(alpha = 0.28f),
                cornerSize = 8.dp,
                stepSize = 2.dp,
                borderWidth = 1.dp
            )
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        PixelIcon(
            icon = icon,
            contentDescription = contentDescription,
            tint = if (active) colorScheme.onPrimary else colorScheme.onSurface,
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
private fun DeckProgressSection(
    fallbackPositionMs: Long,
    durationMs: Long,
    isPlaying: Boolean,
    reducedMotion: Boolean,
    positionMsFlow: StateFlow<Long>?,
    onScrubPreview: (Long) -> Unit,
    onSeekTo: (Long) -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    var isScrubbingSlider by remember { mutableStateOf(false) }
    var scrubSliderFraction by remember { mutableFloatStateOf(0f) }

    val livePositionMs = if (positionMsFlow != null) {
        val flowPos by positionMsFlow.collectAsState()
        flowPos
    } else fallbackPositionMs

    val displayedPositionMs = if (isScrubbingSlider) (scrubSliderFraction * durationMs).toLong() else livePositionMs
    val displayedProgress = if (isScrubbingSlider) scrubSliderFraction
    else if (durationMs > 0L) (livePositionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) else 0f

    PixelWavyGrooveSlider(
        progress = displayedProgress,
        isPlaying = isPlaying && !isScrubbingSlider,
        isScrubbing = isScrubbingSlider,
        reducedMotion = reducedMotion,
        onValueChange = { fraction ->
            isScrubbingSlider = true
            scrubSliderFraction = fraction
            onScrubPreview((fraction * durationMs).toLong())
        },
        onValueChangeFinished = {
            val targetMs = (scrubSliderFraction * durationMs).toLong()
            isScrubbingSlider = false
            onSeekTo(targetMs)
        },
        modifier = Modifier.fillMaxWidth()
    )
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = formatDuration(displayedPositionMs),
            style = PlatterTabularNumberStyle,
            color = colorScheme.onSurfaceVariant
        )
        val remaining = (durationMs - displayedPositionMs).coerceAtLeast(0L)
        Text(
            text = "-${formatDuration(remaining)}",
            style = PlatterTabularNumberStyle,
            color = colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun ConnectedPixelIconToggle(
    icon: PlatterIcon,
    contentDescription: String,
    active: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bg by animateColorAsState(
        targetValue = if (active) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
        animationSpec = tween(180),
        label = "connectedBg"
    )
    val fg by animateColorAsState(
        targetValue = if (active) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
        animationSpec = tween(180),
        label = "connectedFg"
    )
    val cellShape = remember { ExactPixelCornerShape(cornerSize = 6.dp, stepSize = 2.dp) }
    Box(
        modifier = modifier
            .height(42.dp)
            .clip(cellShape)
            .background(bg)
            .then(
                if (active) Modifier.pixelBevelBorder(
                    borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.55f),
                    highlightColor = Color.White.copy(alpha = 0.22f),
                    cornerSize = 6.dp,
                    stepSize = 2.dp,
                    borderWidth = 1.dp
                ) else Modifier
            )
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        PixelIcon(
            icon = icon,
            contentDescription = contentDescription,
            tint = fg,
            modifier = Modifier.size(19.dp)
        )
    }
}

@Composable
private fun ConnectedTextToggle(
    label: String,
    active: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bg by animateColorAsState(
        targetValue = if (active) MaterialTheme.colorScheme.primary else Color.Transparent,
        animationSpec = tween(180),
        label = "rpmBg"
    )
    val fg by animateColorAsState(
        targetValue = if (active) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
        animationSpec = tween(180),
        label = "rpmFg"
    )
    val cellShape = remember { ExactPixelCornerShape(cornerSize = 6.dp, stepSize = 2.dp) }
    Box(
        modifier = modifier
            .height(42.dp)
            .clip(cellShape)
            .background(bg)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = PlatterInstrumentTagStyle.copy(fontSize = 9.5.sp),
            color = fg,
            maxLines = 1
        )
    }
}

/**
 * Iconic **fine-grained pixel-stepped wavy oscilloscope groove slider**:
 * snaps active wave points onto crisp `4.dp × 4.dp` glowing pixel blocks when playing
 * (flattens smoothly when paused), paired with a bevelled pixel needlehead thumb + halo!
 */
@Composable
private fun PixelWavyGrooveSlider(
    progress: Float,
    isPlaying: Boolean,
    isScrubbing: Boolean,
    reducedMotion: Boolean,
    onValueChange: (Float) -> Unit,
    onValueChangeFinished: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colorScheme = MaterialTheme.colorScheme
    val waveAmp by animateFloatAsState(
        targetValue = if (isPlaying && !reducedMotion) 1f else 0f,
        animationSpec = tween(300),
        label = "waveAmp"
    )
    val phase = if (isPlaying && !reducedMotion) {
        val infinite = rememberInfiniteTransition(label = "grooveWave")
        infinite.animateFloat(
            initialValue = 0f,
            targetValue = (2f * PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1600, easing = LinearEasing),
                repeatMode = AnimRepeatMode.Restart
            ),
            label = "wavePhase"
        ).value
    } else 0f

    val clamped = progress.coerceIn(0f, 1f)

    Canvas(
        modifier = modifier
            .height(36.dp)
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    val frac = (offset.x / size.width.toFloat().coerceAtLeast(1f)).coerceIn(0f, 1f)
                    onValueChange(frac)
                    onValueChangeFinished()
                }
            }
            .pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onDragEnd = { onValueChangeFinished() },
                    onDragCancel = { onValueChangeFinished() },
                    onHorizontalDrag = { change, _ ->
                        change.consume()
                        val frac = (change.position.x / size.width.toFloat().coerceAtLeast(1f)).coerceIn(0f, 1f)
                        onValueChange(frac)
                    }
                )
            }
    ) {
        val cy = size.height * 0.5f
        val thumbX = clamped * size.width
        val step = 4.dp.toPx()
        val block = 3.5.dp.toPx()
        val amp = 4.2.dp.toPx() * waveAmp
        val wavelength = 30.dp.toPx()

        // Inactive stepped groove track
        val railStart = (thumbX + 8.dp.toPx()).coerceAtMost(size.width)
        if (railStart < size.width) {
            drawRect(
                color = colorScheme.surfaceContainerHighest,
                topLeft = Offset(railStart, cy - 2.dp.toPx()),
                size = Size(size.width - railStart, 4.dp.toPx())
            )
            drawRect(
                color = colorScheme.outline.copy(alpha = 0.45f),
                topLeft = Offset(railStart, cy - 2.dp.toPx()),
                size = Size(size.width - railStart, 1.dp.toPx())
            )
        }

        // Active pixel-stepped sinusoidal oscilloscope wave!
        val activeEnd = (thumbX - 6.dp.toPx()).coerceAtLeast(0f)
        if (activeEnd > 0f) {
            val cols = (activeEnd / step).roundToInt()
            for (i in 0..cols) {
                val x = i * step
                if (x + block * 0.5f > activeEnd) break
                val rawY = sin((x / wavelength) * (2f * PI.toFloat()) - phase) * amp
                val snappedY = ((rawY / 2.dp.toPx()).roundToInt() * 2.dp.toPx())
                drawRect(
                    color = colorScheme.primary,
                    topLeft = Offset(x, cy + snappedY - block * 0.5f),
                    size = Size(block, block)
                )
                // Crisp top highlight pixel
                drawRect(
                    color = Color.White.copy(alpha = 0.30f),
                    topLeft = Offset(x, cy + snappedY - block * 0.5f),
                    size = Size(block, 1.dp.toPx())
                )
            }
        }

        // Soft rectangular pixel halo around thumb
        val haloW = if (isScrubbing) 18.dp.toPx() else 14.dp.toPx()
        val haloH = if (isScrubbing) 28.dp.toPx() else 24.dp.toPx()
        drawRect(
            color = colorScheme.primary.copy(alpha = if (isScrubbing) 0.30f else 0.18f),
            topLeft = Offset((thumbX - haloW * 0.5f).coerceIn(0f, size.width - haloW), cy - haloH * 0.5f),
            size = Size(haloW, haloH)
        )

        // Bevelled rectangular pixel needlehead thumb
        val thumbW = 8.dp.toPx()
        val thumbH = 20.dp.toPx()
        val left = (thumbX - thumbW * 0.5f).coerceIn(0f, size.width - thumbW)
        drawRect(
            color = colorScheme.onSurface,
            topLeft = Offset(left, cy - thumbH * 0.5f),
            size = Size(thumbW, thumbH)
        )
        drawRect(
            color = colorScheme.primary,
            topLeft = Offset(left + 1.5.dp.toPx(), cy - thumbH * 0.5f + 1.5.dp.toPx()),
            size = Size(thumbW - 3.dp.toPx(), thumbH - 3.dp.toPx())
        )
        drawRect(
            color = Color.White.copy(alpha = 0.45f),
            topLeft = Offset(left + 1.5.dp.toPx(), cy - thumbH * 0.5f + 1.5.dp.toPx()),
            size = Size(thumbW - 3.dp.toPx(), 2.dp.toPx())
        )
    }
}
