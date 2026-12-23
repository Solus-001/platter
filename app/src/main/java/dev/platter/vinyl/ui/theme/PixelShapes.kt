package dev.platter.vinyl.ui.theme

import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import dev.platter.vinyl.ui.turntable.PixelArtEngine
import kotlin.math.ceil
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * Pure helper generating a circular-arc pixel-stepped corner inset list (in logical step units).
 * For example, with `steps = 4`, returns descending x-insets per step row so corners form a
 * refined, jewel-like fine-grained staircase rather than jagged diagonals or blurry circles.
 */
private fun buildCornerStaircase(radiusPx: Float, stepPx: Float): List<Pair<Float, Float>> {
    val safeStep = stepPx.coerceAtLeast(1f)
    val n = (radiusPx / safeStep).roundToInt().coerceAtLeast(1)
    val r = n * safeStep
    val points = ArrayList<Pair<Float, Float>>(n * 2 + 2)
    var prevX = r
    for (row in 0..n) {
        val y = row * safeStep
        val dy = r - y
        val arcX = if (row == n) 0f else {
            val raw = r - sqrt((r * r - dy * dy).coerceAtLeast(0f))
            (raw / safeStep).roundToInt() * safeStep
        }
        val snappedX = arcX.coerceIn(0f, prevX)
        if (row > 0) {
            points.add(prevX to y)
        }
        points.add(snappedX to y)
        prevX = snappedX
    }
    return points
}

/**
 * Builds a closed clockwise [Path] with fine-grained pixel-stepped corners matching [cornerSize]
 * and [stepSize]. Clamps corner radius safely to `min(width, height) / 2` so pill buttons never fold.
 */
fun buildPixelSteppedPath(
    width: Float,
    height: Float,
    cornerPx: Float,
    stepPx: Float
): Path {
    val path = Path()
    if (width <= 0f || height <= 0f) return path
    val safeStep = stepPx.coerceAtLeast(1f)
    val maxR = min(width, height) * 0.5f
    val clampedR = cornerPx.coerceIn(0f, maxR)
    if (clampedR < safeStep * 0.75f) {
        path.moveTo(0f, 0f)
        path.lineTo(width, 0f)
        path.lineTo(width, height)
        path.lineTo(0f, height)
        path.close()
        return path
    }

    val stair = buildCornerStaircase(clampedR, safeStep)

    // Top-left corner (bottom-up from left edge to top edge)
    val firstLeft = stair.last()
    path.moveTo(0f, firstLeft.second)
    for (i in stair.lastIndex downTo 0) {
        path.lineTo(stair[i].first, stair[i].second)
    }
    // Top edge -> Top-right corner (left-to-right descending)
    for (i in 0..stair.lastIndex) {
        path.lineTo(width - stair[i].first, stair[i].second)
    }
    // Right edge -> Bottom-right corner (top-to-bottom moving left)
    for (i in stair.lastIndex downTo 0) {
        path.lineTo(width - stair[i].first, height - stair[i].second)
    }
    // Bottom edge -> Bottom-left corner (right-to-left moving up)
    for (i in 0..stair.lastIndex) {
        path.lineTo(stair[i].first, height - stair[i].second)
    }
    path.close()
    return path
}

/**
 * Fine-grained density-accurate GPU-fast pixel-stepped corner [Shape].
 * Use `stepSize = 2.dp` for delicate high-bit 32-bit HD staircases (never chunky blocks!).
 */
fun PixelCornerShape(
    cornerSize: Dp = 8.dp,
    stepSize: Dp = 2.dp
): Shape = ExactPixelCornerShape(cornerSize = cornerSize, stepSize = stepSize)

/**
 * Density-accurate fine-grained pixel-stepped [CornerBasedShape] so `stepSize = 2.dp`
 * renders at EXACT physical `2.dp` resolution on every DPI AND plugs directly into
 * Material 3's public `Shapes(extraSmall, small, medium, large, extraLarge)` constructor!
 */
@Immutable
class ExactPixelCornerShape(
    val cornerSize: Dp = 8.dp,
    val stepSize: Dp = 2.dp,
    topStart: CornerSize = CornerSize(cornerSize),
    topEnd: CornerSize = CornerSize(cornerSize),
    bottomEnd: CornerSize = CornerSize(cornerSize),
    bottomStart: CornerSize = CornerSize(cornerSize)
) : CornerBasedShape(
    topStart = topStart,
    topEnd = topEnd,
    bottomEnd = bottomEnd,
    bottomStart = bottomStart
) {
    override fun createOutline(
        size: Size,
        topStart: Float,
        topEnd: Float,
        bottomEnd: Float,
        bottomStart: Float,
        layoutDirection: androidx.compose.ui.unit.LayoutDirection
    ): androidx.compose.ui.graphics.Outline {
        val avgCorner = (topStart + topEnd + bottomEnd + bottomStart) * 0.25f
        val scale = if (cornerSize.value > 0f && avgCorner > 0f) (avgCorner / cornerSize.value) else 2.75f
        val stepPx = (stepSize.value * scale).coerceAtLeast(1f)
        return androidx.compose.ui.graphics.Outline.Generic(
            buildPixelSteppedPath(size.width, size.height, avgCorner, stepPx)
        )
    }

    override fun copy(
        topStart: CornerSize,
        topEnd: CornerSize,
        bottomEnd: CornerSize,
        bottomStart: CornerSize
    ): CornerBasedShape = ExactPixelCornerShape(
        cornerSize = cornerSize,
        stepSize = stepSize,
        topStart = topStart,
        topEnd = topEnd,
        bottomEnd = bottomEnd,
        bottomStart = bottomStart
    )

    override fun equals(other: Any?): Boolean =
        other is ExactPixelCornerShape &&
            other.cornerSize == cornerSize &&
            other.stepSize == stepSize &&
            other.topStart == topStart &&
            other.topEnd == topEnd &&
            other.bottomEnd == bottomEnd &&
            other.bottomStart == bottomStart

    override fun hashCode(): Int {
        var result = cornerSize.hashCode()
        result = 31 * result + stepSize.hashCode()
        result = 31 * result + topStart.hashCode()
        result = 31 * result + topEnd.hashCode()
        result = 31 * result + bottomEnd.hashCode()
        result = 31 * result + bottomStart.hashCode()
        return result
    }
}

/**
 * Draws a crisp fine-grained pixel-stepped outer border plus subtle top/left specular
 * pixel bevel highlight and optional bottom/right shadow lip for authentic tactile hardware depth.
 */
fun Modifier.pixelBevelBorder(
    borderColor: Color,
    highlightColor: Color = Color.White.copy(alpha = 0.22f),
    shadowColor: Color = Color.Black.copy(alpha = 0.28f),
    cornerSize: Dp = 10.dp,
    stepSize: Dp = 2.dp,
    borderWidth: Dp = 1.5.dp
): Modifier = drawWithCache {
    val cornerPx = cornerSize.toPx()
    val stepPx = stepSize.toPx().coerceAtLeast(1f)
    val bw = borderWidth.toPx().coerceAtLeast(1f)
    val maxR = min(size.width, size.height) * 0.5f
    val clampedR = cornerPx.coerceIn(0f, maxR)
    val outerPath = buildPixelSteppedPath(size.width, size.height, clampedR, stepPx)

    val insetTop = bw + 0.5f
    val bevelLeft = (clampedR).coerceAtMost(size.width * 0.4f)
    val bevelRight = (size.width - clampedR).coerceAtLeast(size.width * 0.6f)
    val bevelTop = (clampedR).coerceAtMost(size.height * 0.4f)
    val bevelBottom = (size.height - clampedR).coerceAtLeast(size.height * 0.6f)

    onDrawWithContent {
        drawContent()
        clipPath(outerPath) {
            // Subtle inner 1-step top/left specular pixel bevel + bottom/right shadow lip
            if (bevelRight > bevelLeft) {
                drawLine(
                    color = highlightColor,
                    start = Offset(bevelLeft, insetTop),
                    end = Offset(bevelRight, insetTop),
                    strokeWidth = bw * 0.9f
                )
                drawLine(
                    color = shadowColor,
                    start = Offset(bevelLeft, size.height - insetTop),
                    end = Offset(bevelRight, size.height - insetTop),
                    strokeWidth = bw * 0.9f
                )
            }
            if (bevelBottom > bevelTop) {
                drawLine(
                    color = highlightColor.copy(alpha = highlightColor.alpha * 0.72f),
                    start = Offset(insetTop, bevelTop),
                    end = Offset(insetTop, bevelBottom),
                    strokeWidth = bw * 0.9f
                )
                drawLine(
                    color = shadowColor.copy(alpha = shadowColor.alpha * 0.72f),
                    start = Offset(size.width - insetTop, bevelTop),
                    end = Offset(size.width - insetTop, bevelBottom),
                    strokeWidth = bw * 0.9f
                )
            }
            // Crisp inside-aligned stepped hardware border (zero protruding ears or miter spikes!)
            drawPath(
                path = outerPath,
                color = borderColor,
                style = Stroke(width = bw * 1.8f)
            )
        }
    }
}

private val BAYER_DOT_4X4 = intArrayOf(
    0, 8, 2, 10,
    12, 4, 14, 6,
    3, 11, 1, 9,
    15, 7, 13, 5
)

private fun getOrCreateDitherTile(tintArgb: Int, alpha: Float): ImageBitmap {
    val aInt = (alpha.coerceIn(0f, 0.35f) * 255f).roundToInt()
    val key = "dither_tile|$tintArgb|$aInt"
    PixelArtEngine.getCached(key)?.let { return it }

    val tileSize = 16
    val rgb = tintArgb and 0x00FFFFFF
    val pixels = IntArray(tileSize * tileSize)
    for (y in 0 until tileSize) {
        for (x in 0 until tileSize) {
            // Subtle high-bit 4x4 Bayer ordered stipple (sparsely lit pixels for silk grain)
            val b = BAYER_DOT_4X4[((y and 3) shl 2) or (x and 3)]
            val dotAlpha = when {
                b == 0 -> aInt
                b == 5 -> (aInt * 0.55f).roundToInt()
                else -> 0
            }
            pixels[y * tileSize + x] = (dotAlpha shl 24) or rgb
        }
    }
    val bmp = android.graphics.Bitmap.createBitmap(tileSize, tileSize, android.graphics.Bitmap.Config.ARGB_8888)
    bmp.setPixels(pixels, 0, tileSize, 0, 0, tileSize, tileSize)
    val img = bmp.asImageBitmap()
    PixelArtEngine.putCached(key, img)
    return img
}

/**
 * Draws an ultra-subtle cached Bayer ordered-dither texture across any surface or backdrop
 * (`FilterQuality.None`) giving unmistakable fine-grained 32-bit HD craft without harming legibility!
 */
fun Modifier.pixelBackdropDither(
    tint: Color,
    alpha: Float = 0.055f,
    pixelSize: Dp = 2.dp
): Modifier = drawWithCache {
    val tile = getOrCreateDitherTile(tint.toArgbInt(), alpha)
    val tileDrawPx = (tile.width * pixelSize.toPx()).roundToInt().coerceAtLeast(16)
    val cols = ceil(size.width / tileDrawPx).toInt().coerceAtMost(48)
    val rows = ceil(size.height / tileDrawPx).toInt().coerceAtMost(96)
    onDrawBehind {
        for (ry in 0 until rows) {
            val oy = ry * tileDrawPx
            for (rx in 0 until cols) {
                drawImage(
                    image = tile,
                    dstOffset = IntOffset(rx * tileDrawPx, oy),
                    dstSize = IntSize(tileDrawPx, tileDrawPx),
                    filterQuality = FilterQuality.None
                )
            }
        }
    }
}
