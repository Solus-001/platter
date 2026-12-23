package dev.platter.vinyl.ui.turntable

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import dev.platter.vinyl.model.PixelStyle
import dev.platter.vinyl.model.PlinthStyle
import dev.platter.vinyl.model.RpmSpeed
import dev.platter.vinyl.model.Track
import dev.platter.vinyl.model.VinylMaterial
import dev.platter.vinyl.ui.theme.PlatterShapes
import dev.platter.vinyl.ui.theme.PlatterTheme
import dev.platter.vinyl.ui.theme.TurntableArtworkImage
import dev.platter.vinyl.ui.theme.pixelBevelBorder
import dev.platter.vinyl.ui.theme.toArgbInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.roundToLong

/**
 * Flagship high-bit pixel vinyl turntable plinth + spinning disc + stationary specular sheen +
 * tactile scratch-to-seek and radial tap-to-drop gesture engine!
 *
 * Geometry is locked to normalized plinth coordinates (`center = 0.46, 0.52`, `discR = 0.402`)
 * so [TonearmOverlay] tracks every single groove millimeter-perfectly across all screen sizes.
 *
 * All pixel layers hit [PixelArtEngine]'s 24 MB LRU cache first and generate on
 * [Dispatchers.Default] on cache miss — zero main-thread bitmap stalls while maintaining
 * silky 60/120fps GPU `graphicsLayer` vinyl rotation!
 */
@Composable
fun VinylPlatterCanvas(
    track: Track?,
    isPlaying: Boolean,
    progress: Float,
    durationMs: Long,
    rpmSpeed: RpmSpeed,
    pitchPercent: Float,
    vinylMaterial: VinylMaterial,
    plinthStyle: PlinthStyle,
    pixelStyle: PixelStyle,
    showStrobeDots: Boolean,
    hapticsEnabled: Boolean,
    reducedMotion: Boolean,
    modifier: Modifier = Modifier,
    positionMsFlow: StateFlow<Long>? = null,
    onScratchStart: () -> Unit = {},
    onScratchDelta: (deltaMs: Long) -> Unit = {},
    onScratchEnd: (resumePlayback: Boolean) -> Unit = {},
    onDropToFraction: (fraction: Float) -> Unit = {}
) {
    val colorScheme = MaterialTheme.colorScheme
    val ext = PlatterTheme.extendedColors
    val isDark = PlatterTheme.isDark
    val haptics = LocalHapticFeedback.current
    val isPreview = LocalInspectionMode.current

    val primaryArgb = colorScheme.primary.toArgbInt()
    val tertiaryArgb = colorScheme.tertiary.toArgbInt()
    val surfaceArgb = ext.plinthSurface.toArgbInt()
    val bevelArgb = ext.plinthBevel.toArgbInt()
    val brassArgb = ext.brassAccent.toArgbInt()
    val strobeArgb = ext.strobeDot.toArgbInt()
    val trackSeed = track?.albumId ?: track?.id ?: 1L

    val gridDensity = if (pixelStyle == PixelStyle.ORIGINAL_SMOOTH) 224 else 208

    // LRU-cached high-bit pixel layers (computed on Dispatchers.Default when cold, sync only in @Preview).
    val plinthKey = remember(plinthStyle, surfaceArgb, bevelArgb, primaryArgb, isDark) {
        "plinth|${plinthStyle.name}|$surfaceArgb|$bevelArgb|$primaryArgb|$isDark|224"
    }
    val cachedPlinth = remember(plinthKey) { PixelArtEngine.getCached(plinthKey) }
    val plinthBitmap by produceState<ImageBitmap?>(
        initialValue = cachedPlinth ?: if (isPreview) {
            PixelArtEngine.getOrGeneratePlinthBitmap(plinthStyle, surfaceArgb, bevelArgb, primaryArgb, isDark, 224)
        } else null,
        key1 = plinthKey,
        key2 = isPreview
    ) {
        value = cachedPlinth ?: withContext(Dispatchers.Default) {
            PixelArtEngine.getOrGeneratePlinthBitmap(plinthStyle, surfaceArgb, bevelArgb, primaryArgb, isDark, 224)
        }
    }

    val discKey = remember(vinylMaterial, primaryArgb, tertiaryArgb, trackSeed, showStrobeDots, strobeArgb, gridDensity) {
        PixelArtEngine.vinylDiscCacheKey(vinylMaterial, primaryArgb, tertiaryArgb, trackSeed, showStrobeDots, strobeArgb, gridDensity)
    }
    val cachedDisc = remember(discKey) { PixelArtEngine.getCached(discKey) }
    val discBitmap by produceState<ImageBitmap?>(
        initialValue = cachedDisc ?: if (isPreview) {
            PixelArtEngine.getOrGenerateVinylDiscBitmap(vinylMaterial, primaryArgb, tertiaryArgb, trackSeed, showStrobeDots, strobeArgb, gridDensity)
        } else null,
        key1 = discKey,
        key2 = isPreview
    ) {
        value = cachedDisc ?: withContext(Dispatchers.Default) {
            PixelArtEngine.getOrGenerateVinylDiscBitmap(vinylMaterial, primaryArgb, tertiaryArgb, trackSeed, showStrobeDots, strobeArgb, gridDensity)
        }
    }

    val sheenKey = remember(isDark, vinylMaterial, primaryArgb, brassArgb, gridDensity) {
        "sheen|$isDark|${vinylMaterial.name}|$primaryArgb|$brassArgb|$gridDensity"
    }
    val cachedSheen = remember(sheenKey) { PixelArtEngine.getCached(sheenKey) }
    val sheenBitmap by produceState<ImageBitmap?>(
        initialValue = cachedSheen ?: if (isPreview) {
            PixelArtEngine.getOrGenerateVinylSheenOverlayBitmap(isDark, vinylMaterial, primaryArgb, brassArgb, gridDensity)
        } else null,
        key1 = sheenKey,
        key2 = isPreview
    ) {
        value = cachedSheen ?: withContext(Dispatchers.Default) {
            PixelArtEngine.getOrGenerateVinylSheenOverlayBitmap(isDark, vinylMaterial, primaryArgb, brassArgb, gridDensity)
        }
    }

    // Physics-based direct-drive platter rotation with realistic motor inertia!
    // Read exclusively inside graphicsLayer {} so spinning NEVER triggers recomposition.
    var rotationDeg by remember { mutableFloatStateOf(0f) }
    var angularVel by remember { mutableFloatStateOf(0f) }
    var isDraggingPlatter by remember { mutableStateOf(false) }
    var isCueDraggingTonearm by remember { mutableStateOf(false) }
    var cueDragAngleDeg by remember { mutableFloatStateOf(TurntableMath.OUTER_GROOVE_ANGLE_DEG) }

    val currentIsPlaying by rememberUpdatedState(isPlaying)
    val currentRpm by rememberUpdatedState(rpmSpeed)
    val currentPitch by rememberUpdatedState(pitchPercent)
    val currentHaptics by rememberUpdatedState(hapticsEnabled)
    val currentScratchStart by rememberUpdatedState(onScratchStart)
    val currentScratchDelta by rememberUpdatedState(onScratchDelta)
    val currentScratchEnd by rememberUpdatedState(onScratchEnd)
    val currentDropToFraction by rememberUpdatedState(onDropToFraction)

    LaunchedEffect(reducedMotion, isPreview) {
        if (reducedMotion || isPreview) {
            angularVel = 0f
            rotationDeg = 0f
            return@LaunchedEffect
        }
        var lastFrameNs = 0L
        while (true) {
            withFrameNanos { frameNs ->
                if (lastFrameNs != 0L && !isDraggingPlatter) {
                    val dt = ((frameNs - lastFrameNs) / 1_000_000_000f).coerceIn(0f, 0.05f)
                    val targetVel = if (currentIsPlaying) {
                        TurntableMath.angularVelocityDegPerSec(currentRpm, currentPitch)
                    } else {
                        0f
                    }
                    // Smooth motor spin-up (~0.45s) and coast-down inertia (~0.6s)
                    val accelRate = if (targetVel > angularVel) 7.5f else 4.8f
                    angularVel += (targetVel - angularVel) * (dt * accelRate).coerceIn(0f, 1f)
                    if (abs(angularVel) > 0.1f) {
                        rotationDeg = TurntableMath.normalizeDegrees360(rotationDeg + angularVel * dt)
                    }
                }
                lastFrameNs = frameNs
            }
        }
    }

    val useFilter = if (pixelStyle == PixelStyle.ORIGINAL_SMOOTH) FilterQuality.Medium else FilterQuality.None
    val rpmTag = if (rpmSpeed == RpmSpeed.RPM_45) "45 RPM" else "33 RPM"

    BoxWithConstraints(
        modifier = modifier
            .aspectRatio(1f)
            .shadow(
                elevation = if (isDark) 22.dp else 14.dp,
                shape = PlatterShapes.extraLarge,
                ambientColor = ext.plinthShadow,
                spotColor = ext.plinthShadow
            )
            .clip(PlatterShapes.extraLarge)
            .pixelBevelBorder(
                borderColor = colorScheme.outline.copy(alpha = if (isDark) 0.78f else 0.62f),
                highlightColor = if (isDark) Color.White.copy(alpha = 0.24f) else Color.White.copy(alpha = 0.72f),
                shadowColor = Color.Black.copy(alpha = if (isDark) 0.55f else 0.18f),
                cornerSize = 18.dp,
                stepSize = 2.dp,
                borderWidth = 2.dp
            )
    ) {
        val sidePx = constraints.maxWidth.toFloat()
        val platterCenterX = sidePx * 0.46f
        val platterCenterY = sidePx * 0.52f
        val discRadiusPx = sidePx * 0.402f
        val discDiameterDp = maxWidth * 0.804f
        val labelDiameterDp = discDiameterDp * 0.358f
        val grooveOuterR = discRadiusPx * 0.925f
        val grooveInnerR = discRadiusPx * 0.395f

        val discTopLeft = IntOffset(
            x = (platterCenterX - discRadiusPx).roundToInt(),
            y = (platterCenterY - discRadiusPx).roundToInt()
        )
        val labelOffset = IntOffset(
            x = (platterCenterX - discRadiusPx * 0.358f).roundToInt(),
            y = (platterCenterY - discRadiusPx * 0.358f).roundToInt()
        )

        // 1. Machined High-Bit Pixel Plinth Deck Base (with laser-engraved PLTR-01 badge)
        val readyPlinth = plinthBitmap
        if (readyPlinth != null) {
            Image(
                bitmap = readyPlinth,
                contentDescription = null,
                contentScale = ContentScale.FillBounds,
                filterQuality = useFilter,
                modifier = Modifier.fillMaxSize()
            )
        }

        // Subtle recessed inner glow when playing (Material You ambience inside platter cavity)
        if (isPlaying) {
            val cavityGlow = remember(colorScheme.primary, platterCenterX, platterCenterY, discRadiusPx) {
                Brush.radialGradient(
                    colors = listOf(
                        colorScheme.primary.copy(alpha = 0.18f),
                        Color.Transparent
                    ),
                    center = Offset(platterCenterX, platterCenterY),
                    radius = discRadiusPx * 1.08f
                )
            }
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawCircle(
                    brush = cavityGlow,
                    radius = discRadiusPx * 1.08f,
                    center = Offset(platterCenterX, platterCenterY)
                )
            }
        }

        // Single unified pointer dispatcher so tonearm cueing & platter scratching never clash.
        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(durationMs, sidePx) {
                    val pivotX = sidePx * 0.865f
                    val pivotY = sidePx * 0.165f
                    val armLen = sidePx * 0.495f
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val distFromPivot = hypot(down.position.x - pivotX, down.position.y - pivotY)
                        val inTonearmZone = down.position.x > sidePx * 0.72f &&
                            distFromPivot in (armLen * 0.22f)..(armLen * 1.12f)

                        if (inTonearmZone) {
                            var lastBucket = -1
                            var moved = false
                            val finished = drag(down.id) { change ->
                                if (!moved) {
                                    moved = true
                                    isCueDraggingTonearm = true
                                }
                                change.consume()
                                val rawAngleDeg = (atan2(
                                    (change.position.y - pivotY).toDouble(),
                                    (change.position.x - pivotX).toDouble()
                                ) * 180.0 / PI).toFloat()
                                val normalized = ((rawAngleDeg - 95.5f) / 22.0f).coerceIn(0f, 1f)
                                cueDragAngleDeg = TurntableMath.tonearmAngleForProgress(
                                    progress = normalized,
                                    isPlaying = true,
                                    isNeedleDropped = true
                                )
                                val bucket = (normalized * 12f).roundToInt()
                                if (currentHaptics && bucket != lastBucket) {
                                    lastBucket = bucket
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                            }
                            if (moved) {
                                val dropFraction = TurntableMath.progressForTonearmAngle(cueDragAngleDeg)
                                isCueDraggingTonearm = false
                                if (finished) {
                                    if (currentHaptics) {
                                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    }
                                    currentDropToFraction(dropFraction)
                                }
                            }
                            return@awaitEachGesture
                        }

                        val downDx = down.position.x - platterCenterX
                        val downDy = down.position.y - platterCenterY
                        val downDist = hypot(downDx, downDy)
                        if (downDist > discRadiusPx) return@awaitEachGesture

                        var prevAngle = TurntableMath.polarAngleRad(downDx, downDy)
                        var totalMovementPx = 0f
                        var hapticAccumDeg = 0f
                        var startedScratch = false
                        val wasPlaying = currentIsPlaying

                        val dragCompleted = drag(down.id) { change ->
                            val dx = change.position.x - platterCenterX
                            val dy = change.position.y - platterCenterY
                            val currAngle = TurntableMath.polarAngleRad(dx, dy)
                            val deltaRad = TurntableMath.normalizeAngleDeltaRad(currAngle - prevAngle)
                            val deltaDeg = (deltaRad * 180.0 / Math.PI).toFloat()
                            prevAngle = currAngle

                            totalMovementPx += hypot(
                                change.position.x - change.previousPosition.x,
                                change.position.y - change.previousPosition.y
                            )

                            if (!startedScratch && totalMovementPx > 7f) {
                                startedScratch = true
                                isDraggingPlatter = true
                                angularVel = 0f
                                currentScratchStart()
                            }

                            if (startedScratch) {
                                change.consume()
                                rotationDeg = TurntableMath.normalizeDegrees360(rotationDeg + deltaDeg)
                                hapticAccumDeg += abs(deltaDeg)
                                if (currentHaptics && hapticAccumDeg >= 14f) {
                                    hapticAccumDeg = 0f
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                                val deltaMs = ((deltaRad / (2.0 * Math.PI)) * TurntableMath.DEFAULT_SCRATCH_MS_PER_REV).roundToLong()
                                if (deltaMs != 0L) {
                                    currentScratchDelta(deltaMs)
                                }
                            }
                        }

                        if (startedScratch) {
                            isDraggingPlatter = false
                            currentScratchEnd(wasPlaying)
                        } else if (dragCompleted && downDist in grooveInnerR..grooveOuterR) {
                            val fraction = TurntableMath.progressForGrooveRadius(
                                distanceFromCenter = downDist,
                                outerGrooveRadius = grooveOuterR,
                                innerGrooveRadius = grooveInnerR
                            )
                            if (currentHaptics) {
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            }
                            currentDropToFraction(fraction)
                        }
                    }
                }
        ) {
            // 2. Spinning High-Bit Vinyl Disc
            val readyDisc = discBitmap
            if (readyDisc != null) {
                Image(
                    bitmap = readyDisc,
                    contentDescription = track?.let { "${it.title} vinyl record" } ?: "Vinyl record",
                    contentScale = ContentScale.FillBounds,
                    filterQuality = useFilter,
                    modifier = Modifier
                        .offset { discTopLeft }
                        .size(discDiameterDp)
                        .clip(CircleShape)
                        .graphicsLayer { rotationZ = rotationDeg }
                )
            }

            // 3. Rotating Center Paper Label (Pixelized Album Art downsampled cleanly at 512px)
            Box(
                modifier = Modifier
                    .offset { labelOffset }
                    .size(labelDiameterDp)
                    .graphicsLayer { rotationZ = rotationDeg },
                contentAlignment = Alignment.Center
            ) {
                TurntableArtworkImage(
                    artUri = track?.displayArtUri,
                    title = track?.album ?: track?.title ?: "Platter",
                    subtitle = track?.artist ?: "Side A",
                    seed = trackSeed,
                    pixelStyle = pixelStyle,
                    circularLabel = true,
                    rpmLabel = rpmTag,
                    accentColor = colorScheme.primary,
                    secondaryColor = colorScheme.tertiary,
                    contentDescription = track?.album ?: "Vinyl center label",
                    decodeSizePx = 512,
                    modifier = Modifier.fillMaxSize()
                )
            }

            // 4. Stationary High-Bit Specular Light Cones & Machined Center Spindle Cap
            val readySheen = sheenBitmap
            if (readySheen != null) {
                Image(
                    bitmap = readySheen,
                    contentDescription = null,
                    contentScale = ContentScale.FillBounds,
                    filterQuality = useFilter,
                    modifier = Modifier
                        .offset { discTopLeft }
                        .size(discDiameterDp)
                )
            }

            // Subtle live groove tracking indicator ring (isolated leaf for zero parent recomposition)
            if (isPlaying && !reducedMotion) {
                GrooveTrackingRing(
                    fallbackProgress = progress,
                    positionMsFlow = positionMsFlow,
                    durationMs = durationMs,
                    color = colorScheme.primary.copy(alpha = 0.28f),
                    platterCenterX = platterCenterX,
                    platterCenterY = platterCenterY,
                    grooveOuterR = grooveOuterR,
                    grooveInnerR = grooveInnerR
                )
            }

            // 5. Articulated High-Bit Pixel S-Curved Audiophile Tonearm
            TonearmOverlay(
                progress = progress,
                isPlaying = isPlaying,
                pixelStyle = pixelStyle,
                reducedMotion = reducedMotion,
                isCueDragging = isCueDraggingTonearm,
                cueDragAngleDeg = if (isCueDraggingTonearm) cueDragAngleDeg else null,
                positionMsFlow = positionMsFlow,
                durationMs = durationMs,
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

@Composable
private fun GrooveTrackingRing(
    fallbackProgress: Float,
    positionMsFlow: StateFlow<Long>?,
    durationMs: Long,
    color: Color,
    platterCenterX: Float,
    platterCenterY: Float,
    grooveOuterR: Float,
    grooveInnerR: Float
) {
    val liveProgress = if (positionMsFlow != null && durationMs > 0L) {
        val posMs by positionMsFlow.collectAsState()
        (posMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
    } else {
        fallbackProgress.coerceIn(0f, 1f)
    }
    Canvas(modifier = Modifier.fillMaxSize()) {
        val trackRadius = grooveOuterR - liveProgress * (grooveOuterR - grooveInnerR)
        drawCircle(
            color = color,
            radius = trackRadius,
            center = Offset(platterCenterX, platterCenterY),
            style = Stroke(width = 1.dp.toPx())
        )
    }
}
