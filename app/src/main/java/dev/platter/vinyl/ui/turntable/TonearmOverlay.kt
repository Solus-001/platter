package dev.platter.vinyl.ui.turntable

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Image
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import dev.platter.vinyl.model.PixelStyle
import dev.platter.vinyl.ui.theme.PlatterTheme
import dev.platter.vinyl.ui.theme.toArgbInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

/**
 * Precision articulated high-bit pixel S-curved audiophile tonearm overlay.
 *
 * Uses spring physics between parked resting position (`4°` logical) and groove tracking
 * angle (`22°..44°` logical), rasterizing cleanly on the exact same `224x224` pixel grid
 * as the plinth so every metallic highlight, counterweight collar, headshell screw, and
 * glowing micro-stylus LED stays razor-sharp!
 *
 * Reads rapid [positionMsFlow] updates locally inside this leaf composable so parent
 * turntable layers never recompose on 250ms playback ticks, and caches rasterized angles
 * inside [PixelArtEngine]'s LRU cache off the main thread.
 */
@Composable
fun TonearmOverlay(
    progress: Float,
    isPlaying: Boolean,
    pixelStyle: PixelStyle,
    reducedMotion: Boolean,
    modifier: Modifier = Modifier,
    isCueDragging: Boolean = false,
    cueDragAngleDeg: Float? = null,
    positionMsFlow: StateFlow<Long>? = null,
    durationMs: Long = 0L
) {
    val ext = PlatterTheme.extendedColors
    val accentLedArgb = ext.needleLedActive.toArgbInt()
    val brassArgb = ext.brassAccent.toArgbInt()
    val isPreview = LocalInspectionMode.current

    val liveProgress = if (positionMsFlow != null && durationMs > 0L) {
        val posMs by positionMsFlow.collectAsState()
        (posMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
    } else {
        progress
    }

    val targetAngleDeg = if (isCueDragging && cueDragAngleDeg != null) {
        cueDragAngleDeg
    } else {
        TurntableMath.tonearmAngleForProgress(
            progress = liveProgress,
            isPlaying = isPlaying,
            isNeedleDropped = isPlaying
        )
    }

    val animatedAngleDeg by animateFloatAsState(
        targetValue = targetAngleDeg,
        animationSpec = if (reducedMotion || isCueDragging) {
            snap()
        } else {
            spring(
                dampingRatio = Spring.DampingRatioMediumBouncy,
                stiffness = Spring.StiffnessLow
            )
        },
        label = "tonearmSweep"
    )

    // Quantize to 0.5° buckets so rasterization happens only ~once every 4s during steady playback!
    val snappedHalfDeg = (animatedAngleDeg * 2f).roundToInt() / 2f
    val needleDropped = isCueDragging || isPlaying || snappedHalfDeg > TurntableMath.PARKED_ANGLE_DEG + 4f
    val litLed = isPlaying || isCueDragging

    val key = remember(snappedHalfDeg, litLed, needleDropped, accentLedArgb, brassArgb) {
        "arm|$snappedHalfDeg|$litLed|$needleDropped|$accentLedArgb|$brassArgb|224"
    }
    val cachedArm = remember(key) { PixelArtEngine.getCached(key) }
    var displayedArm by remember {
        mutableStateOf<ImageBitmap?>(
            cachedArm ?: if (isPreview) {
                PixelArtEngine.getOrGenerateTonearmBitmap(
                    armProgressAngleDeg = snappedHalfDeg,
                    isPlaying = litLed,
                    isNeedleDropped = needleDropped,
                    accentLedArgb = accentLedArgb,
                    brassAccentArgb = brassArgb,
                    gridSize = 224
                )
            } else {
                null
            }
        )
    }

    LaunchedEffect(key, isPreview) {
        val hit = PixelArtEngine.getCached(key)
        if (hit != null) {
            displayedArm = hit
        } else if (isPreview) {
            displayedArm = PixelArtEngine.getOrGenerateTonearmBitmap(
                armProgressAngleDeg = snappedHalfDeg,
                isPlaying = litLed,
                isNeedleDropped = needleDropped,
                accentLedArgb = accentLedArgb,
                brassAccentArgb = brassArgb,
                gridSize = 224
            )
        } else {
            // Keep prior frame displayed while the new quantized angle rasterizes off-main-thread (zero flicker!)
            displayedArm = withContext(Dispatchers.Default) {
                PixelArtEngine.getOrGenerateTonearmBitmap(
                    armProgressAngleDeg = snappedHalfDeg,
                    isPlaying = litLed,
                    isNeedleDropped = needleDropped,
                    accentLedArgb = accentLedArgb,
                    brassAccentArgb = brassArgb,
                    gridSize = 224
                )
            }
        }
    }

    val useFilter = if (pixelStyle == PixelStyle.ORIGINAL_SMOOTH) FilterQuality.Medium else FilterQuality.None
    val readyBitmap = displayedArm ?: return

    Image(
        bitmap = readyBitmap,
        contentDescription = if (isPlaying) "Tonearm tracking vinyl groove" else "Tonearm parked",
        contentScale = ContentScale.FillBounds,
        filterQuality = useFilter,
        modifier = modifier
    )
}
