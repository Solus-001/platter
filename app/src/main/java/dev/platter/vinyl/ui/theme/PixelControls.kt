package dev.platter.vinyl.ui.theme

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

/**
 * Fine-grained pixel-stepped toggle switch modeled after Braun / Teenage Engineering
 * hardware rocker switches with specular pixel bevel and spring sliding thumb!
 */
@Composable
fun PixelSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    val colorScheme = MaterialTheme.colorScheme
    val trackColor by animateColorAsState(
        targetValue = if (checked) colorScheme.primary else colorScheme.surfaceContainerHighest,
        animationSpec = tween(180),
        label = "pixelSwitchTrack"
    )
    val borderColor by animateColorAsState(
        targetValue = if (checked) colorScheme.primary else colorScheme.outline.copy(alpha = 0.65f),
        animationSpec = tween(180),
        label = "pixelSwitchBorder"
    )
    val thumbColor by animateColorAsState(
        targetValue = if (checked) colorScheme.onPrimary else colorScheme.onSurfaceVariant,
        animationSpec = tween(180),
        label = "pixelSwitchThumb"
    )
    val thumbProgress by animateFloatAsState(
        targetValue = if (checked) 1f else 0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "pixelSwitchPos"
    )

    val trackShape = remember { ExactPixelCornerShape(cornerSize = 6.dp, stepSize = 2.dp) }
    val thumbShape = remember { ExactPixelCornerShape(cornerSize = 4.dp, stepSize = 2.dp) }
    val maxTravelPx = with(LocalDensity.current) { 22.dp.toPx() }
    val interactionSource = remember { MutableInteractionSource() }

    Box(
        modifier = modifier
            .size(width = 50.dp, height = 28.dp)
            .alpha(if (enabled) 1f else 0.45f)
            .clip(trackShape)
            .background(trackColor)
            .pixelBevelBorder(
                borderColor = borderColor,
                highlightColor = Color.White.copy(alpha = if (checked) 0.28f else 0.16f),
                shadowColor = Color.Black.copy(alpha = 0.26f),
                cornerSize = 6.dp,
                stepSize = 2.dp,
                borderWidth = 1.5.dp
            )
            .clickable(
                enabled = enabled,
                role = Role.Switch,
                interactionSource = interactionSource,
                indication = null
            ) { onCheckedChange(!checked) }
            .padding(4.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        Box(
            modifier = Modifier
                .offset { IntOffset((thumbProgress * maxTravelPx).roundToInt(), 0) }
                .size(20.dp)
                .clip(thumbShape)
                .background(thumbColor)
                .pixelBevelBorder(
                    borderColor = if (checked) Color.Black.copy(alpha = 0.18f) else colorScheme.outlineVariant,
                    highlightColor = Color.White.copy(alpha = 0.40f),
                    shadowColor = Color.Black.copy(alpha = 0.20f),
                    cornerSize = 4.dp,
                    stepSize = 2.dp,
                    borderWidth = 1.dp
                ),
            contentAlignment = Alignment.Center
        ) {
            // Tiny center pixel LED indicator dot inside the rocker cap
            Box(
                modifier = Modifier
                    .size(4.dp)
                    .background(
                        color = if (checked) colorScheme.primary else colorScheme.surfaceContainerLow.copy(alpha = 0.7f)
                    )
            )
        }
    }
}

/**
 * Fine-grained pixel-stepped horizontal slider with crisp tick rail, glowing active bar,
 * and bevelled rectangular pixel needlehead thumb!
 */
@Composable
fun PixelSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    onValueChangeFinished: (() -> Unit)? = null,
    enabled: Boolean = true,
    steps: Int = 0
) {
    val colorScheme = MaterialTheme.colorScheme
    val span = (valueRange.endInclusive - valueRange.start).coerceAtLeast(0.0001f)
    val fraction = ((value - valueRange.start) / span).coerceIn(0f, 1f)

    fun emitFromX(xPx: Float, widthPx: Float) {
        val rawFrac = (xPx / widthPx.coerceAtLeast(1f)).coerceIn(0f, 1f)
        val stepped = if (steps > 0) {
            val segments = steps + 1
            ((rawFrac * segments).roundToInt().toFloat() / segments).coerceIn(0f, 1f)
        } else {
            rawFrac
        }
        onValueChange(valueRange.start + stepped * span)
    }

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(30.dp)
            .alpha(if (enabled) 1f else 0.45f)
            .pointerInput(enabled, valueRange, steps) {
                if (!enabled) return@pointerInput
                detectTapGestures { offset ->
                    emitFromX(offset.x, size.width.toFloat())
                    onValueChangeFinished?.invoke()
                }
            }
            .pointerInput(enabled, valueRange, steps) {
                if (!enabled) return@pointerInput
                detectHorizontalDragGestures(
                    onDragEnd = { onValueChangeFinished?.invoke() },
                    onDragCancel = { onValueChangeFinished?.invoke() },
                    onHorizontalDrag = { change, _ ->
                        change.consume()
                        emitFromX(change.position.x, size.width.toFloat())
                    }
                )
            }
    ) {
        val stepPx = 2.dp.toPx()
        val cy = size.height * 0.5f
        val railH = 6.dp.toPx()
        val thumbW = 12.dp.toPx()
        val thumbH = 20.dp.toPx()
        val usableW = (size.width - thumbW).coerceAtLeast(1f)
        val thumbX = fraction * usableW

        // Recessed pixel rail border
        drawRect(
            color = colorScheme.outlineVariant.copy(alpha = 0.72f),
            topLeft = Offset(thumbW * 0.5f - stepPx, cy - railH * 0.5f - 1.dp.toPx()),
            size = Size(usableW + stepPx * 2f, railH + 2.dp.toPx())
        )
        // Inactive track
        drawRect(
            color = colorScheme.surfaceContainerHighest,
            topLeft = Offset(thumbW * 0.5f, cy - railH * 0.5f),
            size = Size(usableW, railH)
        )
        // Fine tick marks along track
        if (steps in 1..20) {
            val tickCount = steps + 1
            for (i in 0..tickCount) {
                val tx = thumbW * 0.5f + (i.toFloat() / tickCount) * usableW
                drawRect(
                    color = colorScheme.onSurfaceVariant.copy(alpha = 0.35f),
                    topLeft = Offset(tx - 1.dp.toPx(), cy - railH * 0.5f - 3.dp.toPx()),
                    size = Size(2.dp.toPx(), 2.dp.toPx())
                )
            }
        }
        // Active pixel-filled rail
        if (thumbX > 0f) {
            drawRect(
                color = colorScheme.primary,
                topLeft = Offset(thumbW * 0.5f, cy - railH * 0.5f),
                size = Size(thumbX, railH)
            )
            // Tiny top specular highlight pixel strip on active rail
            drawRect(
                color = Color.White.copy(alpha = 0.28f),
                topLeft = Offset(thumbW * 0.5f, cy - railH * 0.5f),
                size = Size(thumbX, 2.dp.toPx())
            )
        }

        // Tactile bevelled rectangular pixel thumb cap
        val capLeft = thumbX
        val capTop = cy - thumbH * 0.5f
        // Ground shadow
        drawRect(
            color = Color.Black.copy(alpha = 0.32f),
            topLeft = Offset(capLeft + 2.dp.toPx(), capTop + 2.dp.toPx()),
            size = Size(thumbW, thumbH)
        )
        // Outer crisp cap outline
        drawRect(
            color = colorScheme.onSurface,
            topLeft = Offset(capLeft, capTop),
            size = Size(thumbW, thumbH)
        )
        // Inner cap face
        drawRect(
            color = colorScheme.primary,
            topLeft = Offset(capLeft + 1.5.dp.toPx(), capTop + 1.5.dp.toPx()),
            size = Size(thumbW - 3.dp.toPx(), thumbH - 3.dp.toPx())
        )
        // Top highlight lip
        drawRect(
            color = Color.White.copy(alpha = 0.40f),
            topLeft = Offset(capLeft + 1.5.dp.toPx(), capTop + 1.5.dp.toPx()),
            size = Size(thumbW - 3.dp.toPx(), 2.dp.toPx())
        )
        // Tiny glowing center index notch
        drawRect(
            color = colorScheme.onPrimary,
            topLeft = Offset(capLeft + thumbW * 0.5f - 1.dp.toPx(), capTop + 5.dp.toPx()),
            size = Size(2.dp.toPx(), thumbH - 10.dp.toPx())
        )
    }
}
