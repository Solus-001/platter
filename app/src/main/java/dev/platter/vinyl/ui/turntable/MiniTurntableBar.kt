package dev.platter.vinyl.ui.turntable

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.platter.vinyl.model.PixelStyle
import dev.platter.vinyl.model.PlaybackState
import dev.platter.vinyl.model.TurntableSettings
import dev.platter.vinyl.ui.theme.ExactPixelCornerShape
import dev.platter.vinyl.ui.theme.PixelIcon
import dev.platter.vinyl.ui.theme.PlatterIcon
import dev.platter.vinyl.ui.theme.PlatterTheme
import dev.platter.vinyl.ui.theme.TurntableArtworkImage
import dev.platter.vinyl.ui.theme.pixelBackdropDither
import dev.platter.vinyl.ui.theme.pixelBevelBorder
import dev.platter.vinyl.ui.theme.toArgbInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext

/**
 * Floating fine-grained pixel dock bar showing a live spinning pixel vinyl disc,
 * marquee title/artist, morphing stepped-pixel Play/Pause button, Next button,
 * and recessed pixel groove progress strip!
 */
@Composable
fun MiniTurntableBar(
    playbackState: PlaybackState,
    settings: TurntableSettings,
    onExpand: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    modifier: Modifier = Modifier,
    positionMsFlow: StateFlow<Long>? = null
) {
    val track = playbackState.currentTrack ?: return
    val colorScheme = MaterialTheme.colorScheme
    val ext = PlatterTheme.extendedColors
    val isDark = PlatterTheme.isDark
    val isPreview = LocalInspectionMode.current
    val primaryArgb = colorScheme.primary.toArgbInt()
    val tertiaryArgb = colorScheme.tertiary.toArgbInt()

    val miniKey = remember(settings.vinylMaterial, primaryArgb, tertiaryArgb, track.albumId) {
        "mini|${settings.vinylMaterial.name}|$primaryArgb|$tertiaryArgb|${track.albumId}|56"
    }
    val cachedMini = remember(miniKey) { PixelArtEngine.getCached(miniKey) }
    val miniDisc by produceState<ImageBitmap?>(
        initialValue = cachedMini ?: if (isPreview) {
            PixelArtEngine.getOrGenerateMiniVinylDiscBitmap(
                material = settings.vinylMaterial,
                primaryColorArgb = primaryArgb,
                tertiaryColorArgb = tertiaryArgb,
                seed = track.albumId,
                gridSize = 56
            )
        } else null,
        key1 = miniKey,
        key2 = isPreview
    ) {
        value = cachedMini ?: withContext(Dispatchers.Default) {
            PixelArtEngine.getOrGenerateMiniVinylDiscBitmap(
                material = settings.vinylMaterial,
                primaryColorArgb = primaryArgb,
                tertiaryColorArgb = tertiaryArgb,
                seed = track.albumId,
                gridSize = 56
            )
        }
    }

    var spinDeg by remember { mutableFloatStateOf(0f) }
    val playingState by rememberUpdatedState(playbackState.isPlaying)
    val rpmState by rememberUpdatedState(playbackState.rpmSpeed)
    val pitchState by rememberUpdatedState(playbackState.pitchPercent)
    LaunchedEffect(settings.reducedMotion, isPreview) {
        if (settings.reducedMotion || isPreview) {
            spinDeg = 0f
            return@LaunchedEffect
        }
        var lastNs = 0L
        while (true) {
            withFrameNanos { ns ->
                if (lastNs != 0L && playingState) {
                    val dt = ((ns - lastNs) / 1_000_000_000f).coerceIn(0f, 0.05f)
                    spinDeg = TurntableMath.normalizeDegrees360(
                        spinDeg + TurntableMath.angularVelocityDegPerSec(rpmState, pitchState) * dt * 0.65f
                    )
                }
                lastNs = ns
            }
        }
    }

    val playCorner by animateDpAsState(
        targetValue = if (playbackState.isPlaying) 6.dp else 10.dp,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMediumLow),
        label = "miniPlayCorner"
    )
    val barShape = remember { ExactPixelCornerShape(cornerSize = 12.dp, stepSize = 2.dp) }
    val playShape = remember(playCorner) { ExactPixelCornerShape(cornerSize = playCorner, stepSize = 2.dp) }
    val useFilter = if (settings.pixelStyle == PixelStyle.ORIGINAL_SMOOTH) FilterQuality.Medium else FilterQuality.None

    Box(
        modifier = modifier
            .fillMaxWidth()
            .pointerInput(Unit) {
                var dragAccum = 0f
                detectVerticalDragGestures(
                    onDragStart = { dragAccum = 0f },
                    onDragEnd = { if (dragAccum < -28f) onExpand() },
                    onVerticalDrag = { _, dragAmount -> dragAccum += dragAmount }
                )
            }
            .clip(barShape)
            .background(colorScheme.surfaceContainerHigh)
            .pixelBevelBorder(
                borderColor = colorScheme.outline.copy(alpha = if (isDark) 0.78f else 0.65f),
                highlightColor = ext.pixelHighlight,
                shadowColor = Color.Black.copy(alpha = if (isDark) 0.48f else 0.16f),
                cornerSize = 12.dp,
                stepSize = 2.dp,
                borderWidth = 1.5.dp
            )
            .clickable(onClick = onExpand)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .pixelBackdropDither(tint = colorScheme.primary, alpha = 0.035f, pixelSize = 2.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 10.dp, end = 8.dp, top = 8.dp, bottom = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .graphicsLayer { rotationZ = spinDeg },
                    contentAlignment = Alignment.Center
                ) {
                    val readyMini = miniDisc
                    if (readyMini != null) {
                        Image(
                            bitmap = readyMini,
                            contentDescription = null,
                            filterQuality = useFilter,
                            contentScale = ContentScale.FillBounds,
                            modifier = Modifier.size(46.dp).clip(CircleShape)
                        )
                    }
                    TurntableArtworkImage(
                        artUri = track.displayArtUri,
                        title = track.album,
                        subtitle = track.artist,
                        seed = track.albumId,
                        pixelStyle = settings.pixelStyle,
                        circularLabel = true,
                        accentColor = colorScheme.primary,
                        secondaryColor = colorScheme.tertiary,
                        decodeSizePx = 128,
                        modifier = Modifier.size(20.dp)
                    )
                    Box(
                        modifier = Modifier
                            .size(5.dp)
                            .background(ext.brassAccent, CircleShape)
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = track.title,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.basicMarquee(iterations = Int.MAX_VALUE)
                    )
                    Text(
                        text = if (playbackState.isPlaying) "${track.artist} · Spinning" else "${track.artist} · ${track.album}",
                        style = MaterialTheme.typography.bodySmall,
                        color = colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(playShape)
                        .background(colorScheme.primary)
                        .pixelBevelBorder(
                            borderColor = colorScheme.onPrimary.copy(alpha = 0.25f),
                            highlightColor = Color.White.copy(alpha = 0.36f),
                            shadowColor = Color.Black.copy(alpha = 0.25f),
                            cornerSize = playCorner,
                            stepSize = 2.dp,
                            borderWidth = 1.dp
                        )
                        .clickable(onClick = onPlayPause),
                    contentAlignment = Alignment.Center
                ) {
                    PixelIcon(
                        icon = if (playbackState.isPlaying) PlatterIcon.PAUSE else PlatterIcon.PLAY,
                        contentDescription = if (playbackState.isPlaying) "Pause" else "Play",
                        tint = colorScheme.onPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                }

                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(ExactPixelCornerShape(cornerSize = 6.dp, stepSize = 2.dp))
                        .clickable(onClick = onNext),
                    contentAlignment = Alignment.Center
                ) {
                    PixelIcon(
                        icon = PlatterIcon.SKIP_NEXT,
                        contentDescription = "Next track",
                        tint = colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(19.dp)
                    )
                }
            }

            MiniProgressStrip(
                fallbackProgress = playbackState.progress,
                positionMsFlow = positionMsFlow,
                durationMs = playbackState.durationMs
            )
        }
    }
}

@Composable
private fun MiniProgressStrip(
    fallbackProgress: Float,
    positionMsFlow: StateFlow<Long>?,
    durationMs: Long
) {
    val colorScheme = MaterialTheme.colorScheme
    val liveProgress = if (positionMsFlow != null && durationMs > 0L) {
        val posMs by positionMsFlow.collectAsState()
        (posMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
    } else fallbackProgress.coerceIn(0f, 1f)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, bottom = 5.dp)
            .height(4.dp)
            .background(colorScheme.surfaceContainerHighest)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(liveProgress)
                .height(4.dp)
                .background(colorScheme.primary)
        )
    }
}
