package dev.platter.vinyl.ui.audiolab

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import dev.platter.vinyl.model.EqBand
import dev.platter.vinyl.model.PixelStyle
import kotlin.math.abs

@Composable
fun FrequencyResponseCanvas(
    bands: List<EqBand>,
    enabled: Boolean,
    bassBoostStrength: Float,
    pixelStyle: PixelStyle = PixelStyle.HI_BIT_64,
    modifier: Modifier = Modifier
) {
    val colorScheme = MaterialTheme.colorScheme
    val lineColor = if (enabled) colorScheme.primary else colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
    val accentGlow = if (enabled) colorScheme.tertiary else colorScheme.onSurfaceVariant.copy(alpha = 0.2f)
    val gridColor = colorScheme.outlineVariant.copy(alpha = 0.45f)
    val zeroLineColor = colorScheme.outline.copy(alpha = 0.55f)
    val pixelMode = pixelStyle != PixelStyle.ORIGINAL_SMOOTH

    // Smoothly animate each band gain + bass boost low-shelf lift
    val animatedGains = bands.sortedBy { it.index }.mapIndexed { idx, band ->
        val bassLift = when (idx) {
            0 -> bassBoostStrength * 4.5f
            1 -> bassBoostStrength * 1.6f
            else -> 0f
        }
        val target = if (enabled) (band.levelDb + bassLift).coerceIn(-12f, 12f) else 0f
        val animated by animateFloatAsState(
            targetValue = target,
            animationSpec = spring(dampingRatio = 0.72f, stiffness = 240f),
            label = "eq_curve_band_$idx"
        )
        animated
    }

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(144.dp)
    ) {
        val padH = 20.dp.toPx()
        val padV = 16.dp.toPx()
        val plotW = size.width - padH * 2f
        val plotH = size.height - padV * 2f
        val midY = padV + plotH / 2f

        fun dbToY(db: Float): Float {
            val normalized = (-db / 12f).coerceIn(-1f, 1f)
            return midY + normalized * (plotH / 2f)
        }

        // Horizontal dB reference grid lines (+12, +6, 0, -6, -12)
        listOf(12f, 6f, 0f, -6f, -12f).forEach { db ->
            val y = dbToY(db)
            val isZero = db == 0f
            drawLine(
                color = if (isZero) zeroLineColor else gridColor,
                start = Offset(padH, y),
                end = Offset(size.width - padH, y),
                strokeWidth = if (isZero) 1.6f else 1f,
                pathEffect = if (isZero) {
                    PathEffect.dashPathEffect(floatArrayOf(8f, 6f))
                } else {
                    null
                }
            )
        }

        if (animatedGains.isEmpty()) return@Canvas

        // Build control points
        val bandPoints = animatedGains.mapIndexed { idx, gain ->
            val xFraction = if (animatedGains.size == 1) 0.5f else idx.toFloat() / (animatedGains.size - 1)
            Offset(padH + xFraction * plotW, dbToY(gain))
        }

        // High-Bit pixel-stepped spectrum meter columns interpolated across EQ curve
        if (pixelMode) {
            val columns = when (pixelStyle) {
                PixelStyle.CRISP_48 -> 20
                PixelStyle.ULTRA_96 -> 32
                else -> 24
            }
            val colGap = 3.dp.toPx()
            val colW = (plotW - colGap * (columns - 1)) / columns
            val cellH = 5.dp.toPx()
            val cellGap = 2.5.dp.toPx()
            val step = cellH + cellGap

            for (c in 0 until columns) {
                val u = c.toFloat() / (columns - 1).coerceAtLeast(1)
                val scaledIdx = u * (animatedGains.lastIndex.coerceAtLeast(1))
                val lo = scaledIdx.toInt().coerceIn(0, animatedGains.lastIndex)
                val hi = (lo + 1).coerceAtMost(animatedGains.lastIndex)
                val frac = scaledIdx - lo
                // Smoothstep interpolation for natural EQ curve silhouette
                val smoothFrac = frac * frac * (3f - 2f * frac)
                val db = animatedGains[lo] * (1f - smoothFrac) + animatedGains[hi] * smoothFrac
                val targetY = dbToY(db)
                val x = padH + c * (colW + colGap)

                val minY = minOf(midY, targetY)
                val maxY = maxOf(midY, targetY)
                val span = abs(maxY - minY)

                if (span > 2f) {
                    val cells = (span / step).toInt().coerceAtLeast(1)
                    for (k in 0 until cells) {
                        val cy = if (db >= 0f) {
                            midY - (k + 1) * step
                        } else {
                            midY + k * step + cellGap
                        }
                        val intensity = (k.toFloat() / cells.coerceAtLeast(1)).coerceIn(0f, 1f)
                        val cellColor = if (enabled) {
                            if (intensity > 0.72f) accentGlow.copy(alpha = 0.50f)
                            else lineColor.copy(alpha = 0.22f + intensity * 0.22f)
                        } else {
                            lineColor.copy(alpha = 0.14f)
                        }
                        drawRect(
                            color = cellColor,
                            topLeft = Offset(x, cy),
                            size = Size(colW, cellH)
                        )
                    }
                } else {
                    // Subtle resting 0dB LED pixel dot
                    drawRect(
                        color = gridColor.copy(alpha = if (enabled) 0.75f else 0.35f),
                        topLeft = Offset(x, midY - 1.5.dp.toPx()),
                        size = Size(colW, 3.dp.toPx())
                    )
                }
            }
        }

        // Smooth cubic response curve overlay
        val canvasWidth = size.width
        val allPoints = buildList {
            add(Offset(padH - 4.dp.toPx(), bandPoints.first().y))
            addAll(bandPoints)
            add(Offset(canvasWidth - padH + 4.dp.toPx(), bandPoints.last().y))
        }

        val curvePath = Path().apply {
            moveTo(allPoints.first().x, allPoints.first().y)
            for (i in 0 until allPoints.lastIndex) {
                val p0 = allPoints[i]
                val p1 = allPoints[i + 1]
                val cx = (p0.x + p1.x) / 2f
                cubicTo(cx, p0.y, cx, p1.y, p1.x, p1.y)
            }
        }

        if (!pixelMode) {
            val fillPath = Path().apply {
                addPath(curvePath)
                lineTo(allPoints.last().x, midY)
                lineTo(allPoints.first().x, midY)
                close()
            }
            drawPath(
                path = fillPath,
                brush = Brush.verticalGradient(
                    colors = listOf(
                        lineColor.copy(alpha = if (enabled) 0.30f else 0.08f),
                        accentGlow.copy(alpha = if (enabled) 0.08f else 0.02f),
                        Color.Transparent
                    ),
                    startY = padV,
                    endY = size.height - padV
                )
            )
        }

        // Soft glow under main response line
        if (enabled) {
            drawPath(
                path = curvePath,
                color = lineColor.copy(alpha = 0.25f),
                style = Stroke(width = 8f, cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
        }

        drawPath(
            path = curvePath,
            color = lineColor,
            style = Stroke(width = 3.2f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )

        // Band nodes — crisp pixel squares in Hi-Bit modes, circles in Smooth mode
        bandPoints.forEach { pt ->
            if (pixelMode) {
                val node = 10.dp.toPx()
                val inner = 4.dp.toPx()
                drawRoundRect(
                    color = colorScheme.surfaceContainerLowest,
                    topLeft = Offset(pt.x - node / 2f, pt.y - node / 2f),
                    size = Size(node, node),
                    cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx())
                )
                drawRoundRect(
                    color = lineColor,
                    topLeft = Offset(pt.x - node / 2f, pt.y - node / 2f),
                    size = Size(node, node),
                    cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx()),
                    style = Stroke(width = 2.dp.toPx())
                )
                if (enabled) {
                    drawRect(
                        color = accentGlow,
                        topLeft = Offset(pt.x - inner / 2f, pt.y - inner / 2f),
                        size = Size(inner, inner)
                    )
                }
            } else {
                drawCircle(
                    color = colorScheme.surfaceContainerLowest,
                    radius = 6.dp.toPx(),
                    center = pt
                )
                drawCircle(
                    color = lineColor,
                    radius = 4.5.dp.toPx(),
                    center = pt,
                    style = Stroke(width = 2.4.dp.toPx())
                )
                if (enabled) {
                    drawCircle(
                        color = colorScheme.primary,
                        radius = 2.dp.toPx(),
                        center = pt
                    )
                }
            }
        }
    }
}
