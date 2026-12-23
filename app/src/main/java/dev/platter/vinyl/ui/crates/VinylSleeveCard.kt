package dev.platter.vinyl.ui.crates

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.platter.vinyl.model.AlbumCrate
import dev.platter.vinyl.model.PixelStyle
import dev.platter.vinyl.model.Track
import dev.platter.vinyl.model.VinylMaterial
import dev.platter.vinyl.ui.theme.PixelCornerShape
import dev.platter.vinyl.ui.theme.PixelIcon
import dev.platter.vinyl.ui.theme.PlatterIcon
import dev.platter.vinyl.ui.theme.TurntableArtworkImage
import dev.platter.vinyl.ui.theme.pixelBevelBorder
import dev.platter.vinyl.ui.turntable.PixelArtEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Signature Platter component: a tactile cardboard album sleeve with a colored
 * high-bit pixel-rendered vinyl disc peeking out the right edge. The disc slides
 * further out when pressed or actively spinning.
 */
@Composable
fun VinylSleeveCard(
    album: AlbumCrate,
    isActiveAlbum: Boolean,
    isPlaying: Boolean,
    pixelStyle: PixelStyle,
    showAudioBadges: Boolean,
    reducedMotion: Boolean,
    onClick: () -> Unit,
    onPlayClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colorScheme = MaterialTheme.colorScheme
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()

    val vibrantColor = album.vibrantColorArgb?.let { Color(it) } ?: colorScheme.primary
    val dominantColor = album.dominantColorArgb?.let { Color(it) } ?: colorScheme.primaryContainer

    val targetPeek = when {
        pressed -> 0.28f
        isPlaying && isActiveAlbum -> 0.24f
        isActiveAlbum -> 0.22f
        else -> 0.20f
    }
    val peekFraction by animateFloatAsState(
        targetValue = targetPeek,
        animationSpec = if (reducedMotion) {
            tween(180)
        } else {
            spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow)
        },
        label = "vinyl_peek"
    )
    val pressScale by animateFloatAsState(
        targetValue = if (pressed) 0.97f else 1f,
        animationSpec = spring(dampingRatio = 0.7f, stiffness = 400f),
        label = "sleeve_scale"
    )

    val spinAngle = rememberVinylSpinAngle(active = isPlaying && isActiveAlbum && !reducedMotion)

    Column(
        modifier = modifier
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            }
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            ),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Sleeve + peeking colored vinyl disc composition
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1.26f),
            contentAlignment = Alignment.CenterStart
        ) {
            // Peeking Vinyl Disc behind right edge of sleeve
            Box(
                modifier = Modifier
                    .fillMaxHeight(0.90f)
                    .aspectRatio(1f)
                    .align(Alignment.CenterStart)
                    .graphicsLayer {
                        translationX = size.width * peekFraction
                    }
            ) {
                PeekingVinylDiscCanvas(
                    accentColor = vibrantColor,
                    baseTint = dominantColor,
                    rotationDeg = spinAngle,
                    pixelStyle = pixelStyle,
                    modifier = Modifier.fillMaxSize()
                )
            }

            // Cardboard Album Sleeve (1:1 front face, crisp fine-grained pixel corners)
            val sleeveShape = remember { PixelCornerShape(cornerSize = 8.dp, stepSize = 2.dp) }
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .aspectRatio(1f)
                    .align(Alignment.CenterStart)
                    .shadow(
                        elevation = if (isActiveAlbum) 10.dp else 5.dp,
                        shape = sleeveShape,
                        ambientColor = vibrantColor.copy(alpha = 0.4f),
                        spotColor = dominantColor.copy(alpha = 0.45f)
                    )
                    .clip(sleeveShape)
                    .pixelBevelBorder(
                        borderColor = if (isActiveAlbum) vibrantColor.copy(alpha = 0.9f)
                        else Color.White.copy(alpha = 0.22f),
                        cornerSize = 8.dp,
                        stepSize = 2.dp,
                        borderWidth = if (isActiveAlbum) 1.5.dp else 1.dp
                    )
            ) {
                PixelAlbumArtwork(
                    artUri = album.displayArtUri,
                    albumId = album.albumId,
                    title = album.title,
                    artist = album.artist,
                    dominantColor = dominantColor,
                    vibrantColor = vibrantColor,
                    pixelStyle = pixelStyle,
                    modifier = Modifier.fillMaxSize()
                )

                // Cardboard spine crease + opening lip highlight
                Canvas(modifier = Modifier.fillMaxSize()) {
                    // Left spine crease
                    drawLine(
                        color = Color.White.copy(alpha = 0.22f),
                        start = Offset(4.dp.toPx(), 0f),
                        end = Offset(4.dp.toPx(), size.height),
                        strokeWidth = 1.2.dp.toPx()
                    )
                    drawLine(
                        color = Color.Black.copy(alpha = 0.18f),
                        start = Offset(5.5.dp.toPx(), 0f),
                        end = Offset(5.5.dp.toPx(), size.height),
                        strokeWidth = 1.dp.toPx()
                    )
                    // Right opening shadow lip
                    drawRect(
                        brush = Brush.horizontalGradient(
                            colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.26f)),
                            startX = size.width - 10.dp.toPx(),
                            endX = size.width
                        ),
                        topLeft = Offset(size.width - 10.dp.toPx(), 0f),
                        size = Size(10.dp.toPx(), size.height)
                    )
                }

                // Codec pill top-left
                val leadTrack = album.tracks.firstOrNull()
                if (showAudioBadges && leadTrack != null) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = Color.Black.copy(alpha = 0.56f),
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(8.dp)
                    ) {
                        Text(
                            text = if (leadTrack.isLossless && leadTrack.bitDepth >= 24) {
                                "${leadTrack.codecLabel} 24"
                            } else {
                                leadTrack.codecLabel
                            },
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.4.sp,
                                fontFeatureSettings = "tnum"
                            ),
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }

                // Quick play floating pixel button bottom-right of jacket
                val playShape = remember { PixelCornerShape(cornerSize = 6.dp, stepSize = 2.dp) }
                Surface(
                    shape = playShape,
                    color = if (isActiveAlbum && isPlaying) vibrantColor else Color.Black.copy(alpha = 0.72f),
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(7.dp)
                        .size(28.dp)
                        .pixelBevelBorder(
                            borderColor = Color.White.copy(alpha = 0.3f),
                            cornerSize = 6.dp,
                            stepSize = 2.dp,
                            borderWidth = 1.dp
                        )
                        .clickable(onClick = onPlayClick)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        PixelIcon(
                            icon = if (isActiveAlbum && isPlaying) PlatterIcon.VINYL else PlatterIcon.PLAY,
                            contentDescription = "Play ${album.title}",
                            tint = Color.White,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }
            }
        }

        // Clean sleeve metadata below
        Column(
            modifier = Modifier.padding(horizontal = 2.dp),
            verticalArrangement = Arrangement.spacedBy(1.dp)
        ) {
            Text(
                text = album.title,
                style = MaterialTheme.typography.titleSmall.copy(
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.2).sp
                ),
                color = if (isActiveAlbum) colorScheme.primary else colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = album.artist,
                    style = MaterialTheme.typography.labelSmall,
                    color = colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (album.year > 0) {
                    Text(
                        text = " · ${album.year}",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFeatureSettings = "tnum"
                        ),
                        color = colorScheme.onSurfaceVariant.copy(alpha = 0.85f),
                        maxLines = 1
                    )
                }
            }
        }
    }
}

/**
 * Hero Crate Flipper card used inside the horizontal snap pager at the top of Crates.
 */
@Composable
fun CrateFlipperHeroCard(
    album: AlbumCrate,
    isActiveAlbum: Boolean,
    isPlaying: Boolean,
    pixelStyle: PixelStyle,
    showAudioBadges: Boolean,
    reducedMotion: Boolean,
    onOpenAlbum: () -> Unit,
    onPlayAlbum: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colorScheme = MaterialTheme.colorScheme
    val vibrant = album.vibrantColorArgb?.let { Color(it) } ?: colorScheme.primary
    val dominant = album.dominantColorArgb?.let { Color(it) } ?: colorScheme.primaryContainer
    val spinAngle = rememberVinylSpinAngle(active = isPlaying && isActiveAlbum && !reducedMotion)
    val peekOffset by animateFloatAsState(
        targetValue = if (isActiveAlbum && isPlaying) 0.38f else 0.28f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow),
        label = "hero_peek"
    )

    val heroShape = remember { PixelCornerShape(cornerSize = 12.dp, stepSize = 2.dp) }
    val heroSleeveShape = remember { PixelCornerShape(cornerSize = 8.dp, stepSize = 2.dp) }
    val spinBtnShape = remember { PixelCornerShape(cornerSize = 6.dp, stepSize = 2.dp) }

    Surface(
        shape = heroShape,
        color = colorScheme.surfaceContainerLow,
        tonalElevation = 4.dp,
        modifier = modifier
            .fillMaxWidth()
            .height(186.dp)
            .pixelBevelBorder(
                borderColor = vibrant.copy(alpha = 0.6f),
                highlightColor = Color.White.copy(alpha = 0.22f),
                shadowColor = Color.Black.copy(alpha = 0.34f),
                cornerSize = 12.dp,
                stepSize = 2.dp,
                borderWidth = 1.5.dp
            )
            .clip(heroShape)
            .clickable(onClick = onOpenAlbum)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.linearGradient(
                        colors = listOf(
                            dominant.copy(alpha = 0.45f),
                            colorScheme.surfaceContainerLow
                        )
                    )
                )
                .padding(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxSize(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Hero sleeve + peeking pixel vinyl
                Box(
                    modifier = Modifier
                        .width(196.dp)
                        .fillMaxHeight(),
                    contentAlignment = Alignment.CenterStart
                ) {
                    Box(
                        modifier = Modifier
                            .size(134.dp)
                            .align(Alignment.CenterStart)
                            .graphicsLayer {
                                translationX = size.width * peekOffset
                            }
                    ) {
                        PeekingVinylDiscCanvas(
                            accentColor = vibrant,
                            baseTint = dominant,
                            rotationDeg = spinAngle,
                            pixelStyle = pixelStyle,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(148.dp)
                            .align(Alignment.CenterStart)
                            .shadow(10.dp, heroSleeveShape)
                            .clip(heroSleeveShape)
                            .pixelBevelBorder(
                                borderColor = Color.White.copy(alpha = 0.25f),
                                cornerSize = 8.dp,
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

                // Right metadata column
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        if (showAudioBadges) {
                            val firstTrack = album.tracks.firstOrNull()
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = vibrant.copy(alpha = 0.22f)
                            ) {
                                Text(
                                    text = firstTrack?.audioQualityLabel ?: "LP VINYL",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 9.5.sp,
                                        fontFeatureSettings = "tnum"
                                    ),
                                    color = colorScheme.onSurface,
                                    maxLines = 1,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }

                        Text(
                            text = album.title,
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = (-0.4).sp
                            ),
                            color = colorScheme.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = album.artist,
                            style = MaterialTheme.typography.bodySmall,
                            color = colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${album.tracks.size} tracks · ${formatTotalDuration(album.totalDurationMs)}",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFeatureSettings = "tnum"
                            ),
                            color = colorScheme.onSurfaceVariant.copy(alpha = 0.85f)
                        )
                    }

                    Surface(
                        shape = spinBtnShape,
                        color = vibrant,
                        modifier = Modifier
                            .clip(spinBtnShape)
                            .pixelBevelBorder(
                                borderColor = Color.White.copy(alpha = 0.28f),
                                cornerSize = 6.dp,
                                stepSize = 2.dp,
                                borderWidth = 1.dp
                            )
                            .clickable(onClick = onPlayAlbum)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            PixelIcon(
                                icon = if (isActiveAlbum && isPlaying) PlatterIcon.VINYL else PlatterIcon.PLAY,
                                contentDescription = "Spin album",
                                tint = Color.White,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = if (isActiveAlbum && isPlaying) "SPINNING" else "SPIN LP",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = Color.White
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Compact sleeve thumbnail with tiny peeking disc edge for Track rows.
 */
@Composable
fun MiniVinylSleeve(
    track: Track,
    accentColor: Color,
    dominantColor: Color,
    pixelStyle: PixelStyle,
    size: Dp = 48.dp,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier.size(width = size + 10.dp, height = size),
        contentAlignment = Alignment.CenterStart
    ) {
        Box(
            modifier = Modifier
                .size(size * 0.88f)
                .align(Alignment.CenterEnd)
        ) {
            PeekingVinylDiscCanvas(
                accentColor = accentColor,
                baseTint = dominantColor,
                rotationDeg = 0f,
                pixelStyle = pixelStyle,
                modifier = Modifier.fillMaxSize()
            )
        }
        Box(
            modifier = Modifier
                .size(size)
                .align(Alignment.CenterStart)
                .clip(RoundedCornerShape(10.dp))
                .border(0.75.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(10.dp))
        ) {
            PixelAlbumArtwork(
                artUri = track.displayArtUri,
                albumId = track.albumId,
                title = track.album,
                artist = track.artist,
                dominantColor = dominantColor,
                vibrantColor = accentColor,
                pixelStyle = pixelStyle,
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

/**
 * High-bit pixelized vinyl disc powered by [PixelArtEngine] matching the flagship turntable deck.
 */
@Composable
internal fun PeekingVinylDiscCanvas(
    accentColor: Color,
    baseTint: Color,
    rotationDeg: Float,
    pixelStyle: PixelStyle,
    modifier: Modifier = Modifier
) {
    val primaryArgb = accentColor.toArgb()
    val tertiaryArgb = baseTint.toArgb()
    val gridSize = when (pixelStyle) {
        PixelStyle.CRISP_48 -> 56
        PixelStyle.HI_BIT_64 -> 72
        PixelStyle.ULTRA_96 -> 96
        PixelStyle.ORIGINAL_SMOOTH -> 128
    }
    val inPreview = LocalInspectionMode.current
    val seed = primaryArgb.toLong() xor tertiaryArgb.toLong()
    val cacheKey = remember(primaryArgb, tertiaryArgb, gridSize) {
        PixelArtEngine.vinylDiscCacheKey(
            material = VinylMaterial.ALBUM_SPLATTER,
            primaryColorArgb = primaryArgb,
            tertiaryColorArgb = tertiaryArgb,
            seed = seed,
            showStrobeDots = false,
            strobeDotArgb = primaryArgb,
            gridSize = gridSize
        )
    }
    val cachedNow = remember(cacheKey) { PixelArtEngine.getCached(cacheKey) }
    val discBitmap: ImageBitmap? = when {
        cachedNow != null -> cachedNow
        inPreview -> remember(cacheKey) {
            PixelArtEngine.getOrGenerateVinylDiscBitmap(
                material = VinylMaterial.ALBUM_SPLATTER,
                primaryColorArgb = primaryArgb,
                tertiaryColorArgb = tertiaryArgb,
                seed = seed,
                showStrobeDots = false,
                strobeDotArgb = primaryArgb,
                gridSize = gridSize
            )
        }
        else -> {
            val loaded by produceState<ImageBitmap?>(initialValue = null, key1 = cacheKey) {
                value = withContext(Dispatchers.Default) {
                    PixelArtEngine.getOrGenerateVinylDiscBitmap(
                        material = VinylMaterial.ALBUM_SPLATTER,
                        primaryColorArgb = primaryArgb,
                        tertiaryColorArgb = tertiaryArgb,
                        seed = seed,
                        showStrobeDots = false,
                        strobeDotArgb = primaryArgb,
                        gridSize = gridSize
                    )
                }
            }
            loaded
        }
    }

    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        if (discBitmap != null) {
            Image(
                bitmap = discBitmap,
                contentDescription = null,
                contentScale = ContentScale.Fit,
                filterQuality = if (pixelStyle == PixelStyle.ORIGINAL_SMOOTH) FilterQuality.Medium else FilterQuality.None,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { rotationZ = rotationDeg }
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(CircleShape)
                    .background(Color(0xFF15161B))
            )
        }
        // Matching crisp colored center label + spindle dot
        Box(
            modifier = Modifier
                .fillMaxSize(0.35f)
                .clip(CircleShape)
                .background(accentColor)
                .border(1.dp, Color.Black.copy(alpha = 0.28f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize(0.24f)
                    .clip(CircleShape)
                    .background(Color(0xFFECE6DC))
            )
        }
    }
}

/**
 * Shared sleeve artwork delegating directly to [TurntableArtworkImage] so local media art,
 * cached online-fetched covers, and deterministic hi-bit fallback sleeves stay 100% cohesive!
 */
@Composable
internal fun PixelAlbumArtwork(
    artUri: String?,
    albumId: Long,
    title: String,
    artist: String,
    dominantColor: Color,
    vibrantColor: Color,
    pixelStyle: PixelStyle,
    modifier: Modifier = Modifier
) {
    TurntableArtworkImage(
        artUri = artUri,
        title = title,
        subtitle = artist,
        seed = albumId,
        pixelStyle = pixelStyle,
        circularLabel = false,
        accentColor = vibrantColor,
        secondaryColor = dominantColor,
        shape = RoundedCornerShape(0.dp),
        modifier = modifier
    )
}

@Composable
private fun rememberVinylSpinAngle(active: Boolean): Float {
    if (!active) return 0f
    val transition = rememberInfiniteTransition(label = "sleeve_vinyl_spin")
    val angle by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 5400, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "sleeve_vinyl_angle"
    )
    return angle
}
