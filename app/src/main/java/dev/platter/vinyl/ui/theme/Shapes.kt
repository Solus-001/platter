package dev.platter.vinyl.ui.theme

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.SingletonImageLoader
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.request.allowHardware
import coil3.toBitmap
import dev.platter.vinyl.model.PixelStyle
import dev.platter.vinyl.model.Track
import dev.platter.vinyl.ui.turntable.PixelArtEngine
import dev.platter.vinyl.ui.turntable.TurntableMath
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Locale

/**
 * Fine-grained pixel-stepped shape tokens (`ExactPixelCornerShape` with delicate `2.dp` steps)
 * used cohesively across every card, button, dialog, chip, and deck surface in Platter!
 */
val PlatterShapes = Shapes(
    extraSmall = ExactPixelCornerShape(cornerSize = 4.dp, stepSize = 2.dp),
    small = ExactPixelCornerShape(cornerSize = 6.dp, stepSize = 2.dp),
    medium = ExactPixelCornerShape(cornerSize = 10.dp, stepSize = 2.dp),
    large = ExactPixelCornerShape(cornerSize = 14.dp, stepSize = 2.dp),
    extraLarge = ExactPixelCornerShape(cornerSize = 18.dp, stepSize = 2.dp)
)

/** Fine-grained pixel badge showing audio codec / Hi-Res status (e.g. `FLAC · 24-bit/96 kHz`). */
@Composable
fun HiResBadge(
    text: String,
    isLossless: Boolean,
    modifier: Modifier = Modifier
) {
    val ext = PlatterTheme.extendedColors
    val badgeShape = remember { ExactPixelCornerShape(cornerSize = 6.dp, stepSize = 2.dp) }
    val containerColor = if (isLossless) ext.hiResContainer else MaterialTheme.colorScheme.secondaryContainer
    val contentColor = if (isLossless) ext.hiResContent else MaterialTheme.colorScheme.onSecondaryContainer
    val borderColor = if (isLossless) {
        MaterialTheme.colorScheme.primary.copy(alpha = 0.65f)
    } else {
        MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)
    }

    Box(
        modifier = modifier
            .clip(badgeShape)
            .background(containerColor)
            .pixelBevelBorder(
                borderColor = borderColor,
                highlightColor = ext.pixelHighlight,
                shadowColor = Color.Black.copy(alpha = 0.25f),
                cornerSize = 6.dp,
                stepSize = 2.dp,
                borderWidth = 1.dp
            )
            .padding(horizontal = 8.dp, vertical = 4.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(5.dp)
                    .background(
                        color = if (isLossless) MaterialTheme.colorScheme.primary else contentColor.copy(alpha = 0.7f)
                    )
            )
            Text(
                text = text.uppercase(Locale.ROOT),
                style = PlatterInstrumentTagStyle.copy(
                    fontSize = 8.sp,
                    letterSpacing = 0.45.sp
                ),
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/** Overload accepting a [Track] directly. */
@Composable
fun HiResBadge(
    track: Track,
    modifier: Modifier = Modifier
) {
    HiResBadge(
        text = audioFormatBadgeText(track),
        isLossless = track.isLossless,
        modifier = modifier
    )
}

/** Fine-grained pixel section header with crisp Silkscreen optional subtitle & trailing slot. */
@Composable
fun ExpressiveSectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    trailing: (@Composable () -> Unit)? = null
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(width = 4.dp, height = 14.dp)
                        .background(MaterialTheme.colorScheme.primary)
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (trailing != null) {
            trailing()
        }
    }
}

/** Tactile pixel-bevelled hardware surface container card used across all Platter screens. */
@Composable
fun PlatterSurfaceCard(
    modifier: Modifier = Modifier,
    shape: Shape = PlatterShapes.large,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainer,
    borderColor: Color = MaterialTheme.colorScheme.outline.copy(alpha = 0.65f),
    tonalElevation: Dp = 1.dp,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    content: @Composable () -> Unit
) {
    val ext = PlatterTheme.extendedColors
    val cornerSize = when (shape) {
        is ExactPixelCornerShape -> shape.cornerSize
        else -> 14.dp
    }
    val stepSize = when (shape) {
        is ExactPixelCornerShape -> shape.stepSize
        else -> 2.dp
    }

    Surface(
        modifier = modifier
            .clip(shape)
            .pixelBevelBorder(
                borderColor = borderColor,
                highlightColor = ext.pixelHighlight,
                shadowColor = Color.Black.copy(alpha = if (PlatterTheme.isDark) 0.36f else 0.14f),
                cornerSize = cornerSize,
                stepSize = stepSize,
                borderWidth = 1.5.dp
            ),
        shape = shape,
        color = containerColor,
        tonalElevation = tonalElevation
    ) {
        Box(modifier = Modifier.padding(contentPadding)) {
            content()
        }
    }
}

/**
 * Shared LRU-cached high-bit pixel artwork renderer for sleeves, track thumbnails,
 * mini vinyl labels, and the main spinning turntable disc.
 */
@Composable
fun TurntableArtworkImage(
    artUri: String?,
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String = "",
    seed: Long = 0L,
    pixelStyle: PixelStyle = PlatterTheme.pixelStyle,
    circularLabel: Boolean = false,
    rpmLabel: String? = null,
    accentColor: Color = MaterialTheme.colorScheme.primary,
    secondaryColor: Color = MaterialTheme.colorScheme.tertiary,
    shape: Shape = if (circularLabel) CircleShape else PlatterShapes.medium,
    contentDescription: String? = title,
    decodeSizePx: Int = 256
) {
    val accentArgb = accentColor.toArgbInt()
    val secondaryArgb = secondaryColor.toArgbInt()
    val targetGrid = (if (pixelStyle.gridSize > 0) pixelStyle.gridSize else 72).coerceIn(48, 96)
    val isPreview = LocalInspectionMode.current

    val fbKey = PixelArtEngine.fallbackArtworkCacheKey(
        seed = seed,
        title = title,
        subtitle = subtitle,
        primaryColorArgb = accentArgb,
        secondaryColorArgb = secondaryArgb,
        gridSize = targetGrid,
        circularLabel = circularLabel,
        rpmLabel = rpmLabel
    )
    val cachedFallback = remember(fbKey) { PixelArtEngine.getCached(fbKey) }
    val fallbackBitmap by produceState<ImageBitmap?>(
        initialValue = cachedFallback ?: if (isPreview) {
            PixelArtEngine.getOrGenerateFallbackArtworkBitmap(
                seed = seed,
                title = title,
                subtitle = subtitle,
                primaryColorArgb = accentArgb,
                secondaryColorArgb = secondaryArgb,
                gridSize = targetGrid,
                circularLabel = circularLabel,
                rpmLabel = rpmLabel
            )
        } else null,
        key1 = fbKey,
        key2 = isPreview
    ) {
        if (value == null) {
            value = withContext(Dispatchers.Default) {
                PixelArtEngine.getOrGenerateFallbackArtworkBitmap(
                    seed = seed,
                    title = title,
                    subtitle = subtitle,
                    primaryColorArgb = accentArgb,
                    secondaryColorArgb = secondaryArgb,
                    gridSize = targetGrid,
                    circularLabel = circularLabel,
                    rpmLabel = rpmLabel
                )
            }
        }
    }

    val context = LocalContext.current
    val safeDecodePx = decodeSizePx.coerceIn(64, 512)
    val artCacheKey = if (!artUri.isNullOrBlank() && pixelStyle != PixelStyle.ORIGINAL_SMOOTH) {
        "pixart|$artUri|${pixelStyle.name}|$circularLabel|$safeDecodePx"
    } else null
    var pixelizedRemoteBitmap by remember(artCacheKey) {
        mutableStateOf(artCacheKey?.let { PixelArtEngine.getCached(it) })
    }

    if (artCacheKey != null && pixelizedRemoteBitmap == null) {
        LaunchedEffect(artCacheKey) {
            val loaded = withContext(Dispatchers.IO) {
                runCatching {
                    val request = ImageRequest.Builder(context)
                        .data(artUri)
                        .allowHardware(false)
                        .size(safeDecodePx, safeDecodePx)
                        .build()
                    val result = SingletonImageLoader.get(context).execute(request)
                    if (result is SuccessResult) {
                        val bmp: Bitmap = result.image.toBitmap()
                        withContext(Dispatchers.Default) {
                            PixelArtEngine.pixelizeBitmapCached(
                                cacheKey = artCacheKey,
                                source = bmp,
                                gridSize = pixelStyle.gridSize.coerceIn(32, 128),
                                paletteDither = true,
                                levelsPerChannel = 16,
                                circularMask = circularLabel
                            )
                        }
                    } else null
                }.getOrNull()
            }
            if (loaded != null) pixelizedRemoteBitmap = loaded
        }
    }

    Box(
        modifier = modifier
            .clip(shape)
            .background(
                if (fallbackBitmap == null && pixelizedRemoteBitmap == null) accentColor.copy(alpha = 0.25f)
                else MaterialTheme.colorScheme.surfaceContainerHighest
            ),
        contentAlignment = Alignment.Center
    ) {
        val readyFallback = fallbackBitmap
        when {
            !artUri.isNullOrBlank() && pixelStyle == PixelStyle.ORIGINAL_SMOOTH -> {
                if (readyFallback != null) {
                    Image(
                        bitmap = readyFallback,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        filterQuality = FilterQuality.None,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                val request = remember(artUri, safeDecodePx) {
                    ImageRequest.Builder(context)
                        .data(artUri)
                        .size(safeDecodePx, safeDecodePx)
                        .build()
                }
                AsyncImage(
                    model = request,
                    contentDescription = contentDescription,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
            pixelizedRemoteBitmap != null -> {
                Image(
                    bitmap = pixelizedRemoteBitmap!!,
                    contentDescription = contentDescription,
                    contentScale = ContentScale.Crop,
                    filterQuality = FilterQuality.None,
                    modifier = Modifier.fillMaxSize()
                )
            }
            readyFallback != null -> {
                Image(
                    bitmap = readyFallback,
                    contentDescription = contentDescription,
                    contentScale = ContentScale.Crop,
                    filterQuality = FilterQuality.None,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
        if (circularLabel) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawCircle(
                    color = Color.Black.copy(alpha = 0.28f),
                    radius = size.minDimension * 0.5f,
                    style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.5.dp.toPx())
                )
            }
        }
    }
}

/** Formats milliseconds into tabular `m:ss` or `h:mm:ss`. */
fun formatDuration(ms: Long): String = TurntableMath.formatTimecode(ms)

/** Formats file size in bytes into human-readable MB / KB strings. */
fun formatFileSize(bytes: Long): String {
    if (bytes <= 0L) return "—"
    val mb = bytes / (1024.0 * 1024.0)
    return if (mb >= 1.0) String.format(Locale.ROOT, "%.1f MB", mb)
    else String.format(Locale.ROOT, "%d KB", (bytes / 1024L).coerceAtLeast(1L))
}

/** Clean badge copy for a track's codec & resolution. */
fun audioFormatBadgeText(track: Track): String = track.audioQualityLabel
