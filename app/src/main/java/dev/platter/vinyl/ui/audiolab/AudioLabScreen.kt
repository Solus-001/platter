package dev.platter.vinyl.ui.audiolab

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.platter.vinyl.model.EqBand
import dev.platter.vinyl.model.EqPreset
import dev.platter.vinyl.model.EqState
import dev.platter.vinyl.model.PlaybackState
import dev.platter.vinyl.model.PlatterActions
import dev.platter.vinyl.model.RpmSpeed
import dev.platter.vinyl.model.TurntableSettings
import dev.platter.vinyl.ui.crates.formatCountdown
import dev.platter.vinyl.ui.theme.PixelCornerShape
import dev.platter.vinyl.ui.theme.PixelIcon
import dev.platter.vinyl.ui.theme.PixelSlider
import dev.platter.vinyl.ui.theme.PixelSwitch
import dev.platter.vinyl.ui.theme.PlatterIcon
import dev.platter.vinyl.ui.theme.pixelBevelBorder
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
fun AudioLabScreen(
    playbackState: PlaybackState,
    eqState: EqState,
    settings: TurntableSettings,
    actions: PlatterActions,
    bottomContentPadding: Dp = 188.dp,
    modifier: Modifier = Modifier
) {
    val colorScheme = MaterialTheme.colorScheme
    val haptics = LocalHapticFeedback.current
    val cardShape = remember { PixelCornerShape(cornerSize = 10.dp, stepSize = 2.dp) }
    val meterShape = remember { PixelCornerShape(cornerSize = 8.dp, stepSize = 2.dp) }
    val iconShape = remember { PixelCornerShape(cornerSize = 6.dp, stepSize = 2.dp) }
    val chipShape = remember { PixelCornerShape(cornerSize = 6.dp, stepSize = 2.dp) }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = 12.dp,
            bottom = bottomContentPadding
        ),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        // Editorial header
        item(key = "header", contentType = "header") {
            AudioLabHeader(eqEnabled = eqState.enabled)
        }

        // 5-band Graphic Equalizer Card
        item(key = "eq_card", contentType = "eq_card") {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(cardShape)
                    .background(colorScheme.surfaceContainerLow)
                    .pixelBevelBorder(
                        borderColor = colorScheme.outlineVariant.copy(alpha = 0.7f),
                        highlightColor = Color.White.copy(alpha = 0.16f),
                        shadowColor = Color.Black.copy(alpha = 0.3f),
                        cornerSize = 10.dp,
                        stepSize = 2.dp,
                        borderWidth = 1.5.dp
                    )
                    .padding(18.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(iconShape)
                                    .background(
                                        if (eqState.enabled) colorScheme.primaryContainer
                                        else colorScheme.surfaceContainerHighest
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                PixelIcon(
                                    icon = PlatterIcon.EQ,
                                    contentDescription = null,
                                    tint = if (eqState.enabled) colorScheme.onPrimaryContainer
                                    else colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Column {
                                Text(
                                    text = "5-Band Equalizer",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = colorScheme.onSurface
                                )
                                Text(
                                    text = if (eqState.enabled) "Active · ${eqState.preset.displayName}" else "Bypassed · Direct path",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        PixelSwitch(
                            checked = eqState.enabled,
                            onCheckedChange = { enabled ->
                                if (settings.hapticsEnabled) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                actions.onSetEqEnabled(enabled)
                            }
                        )
                    }

                    // Recessed pixel meter scope housing the live curve + pixel spectrum bars
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(meterShape)
                            .background(colorScheme.surfaceContainerLowest)
                            .pixelBevelBorder(
                                borderColor = colorScheme.outlineVariant.copy(alpha = 0.65f),
                                highlightColor = Color.Black.copy(alpha = 0.25f),
                                shadowColor = Color.White.copy(alpha = 0.08f),
                                cornerSize = 8.dp,
                                stepSize = 2.dp,
                                borderWidth = 1.dp
                            )
                    ) {
                        FrequencyResponseCanvas(
                            bands = eqState.bands,
                            enabled = eqState.enabled,
                            bassBoostStrength = eqState.bassBoostStrength,
                            pixelStyle = settings.pixelStyle,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Text(
                            text = "+12DB",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp),
                            color = colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(end = 10.dp, top = 6.dp)
                        )
                        Text(
                            text = "-12DB",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp),
                            color = colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(end = 10.dp, bottom = 6.dp)
                        )
                    }

                    // Preset selector strip
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        EqPreset.entries.forEach { preset ->
                            val selected = eqState.preset == preset
                            val bg by animateColorAsState(
                                targetValue = if (selected) colorScheme.primary else colorScheme.surfaceContainerHighest,
                                animationSpec = tween(180),
                                label = "eq_preset_bg"
                            )
                            val fg by animateColorAsState(
                                targetValue = if (selected) colorScheme.onPrimary else colorScheme.onSurface,
                                animationSpec = tween(180),
                                label = "eq_preset_fg"
                            )
                            Box(
                                modifier = Modifier
                                    .clip(chipShape)
                                    .background(bg)
                                    .pixelBevelBorder(
                                        borderColor = if (selected) colorScheme.primary else colorScheme.outlineVariant.copy(alpha = 0.5f),
                                        cornerSize = 6.dp,
                                        stepSize = 2.dp,
                                        borderWidth = 1.dp
                                    )
                                    .clickable {
                                        if (settings.hapticsEnabled) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        actions.onSelectEqPreset(preset)
                                    }
                                    .padding(horizontal = 12.dp, vertical = 8.dp)
                            ) {
                                Text(
                                    text = preset.displayName.uppercase(),
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontSize = 9.sp,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                    ),
                                    color = fg,
                                    maxLines = 1
                                )
                            }
                        }
                    }

                    // 5 Vertical Tactile Pixel EQ Faders
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        eqState.bands.sortedBy { it.index }.forEach { band ->
                            VerticalEqFader(
                                band = band,
                                enabled = eqState.enabled,
                                hapticsEnabled = settings.hapticsEnabled,
                                onValueChange = { newDb ->
                                    actions.onSetEqBandLevel(band.index, newDb)
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    // Sub-Bass Depth slider
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Sub-Bass Depth",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = colorScheme.onSurface
                            )
                            Text(
                                text = "${(eqState.bassBoostStrength * 100f).roundToInt()}%",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = if (eqState.enabled) colorScheme.primary else colorScheme.onSurfaceVariant
                            )
                        }
                        PixelSlider(
                            value = eqState.bassBoostStrength,
                            onValueChange = actions.onSetBassBoostStrength,
                            valueRange = 0f..1f,
                            enabled = eqState.enabled
                        )
                    }
                }
            }
        }

        // Analog Turntable Calibration Card
        item(key = "calibration_card", contentType = "calibration_card") {
            AnalogCalibrationCard(
                playbackState = playbackState,
                settings = settings,
                actions = actions
            )
        }

        // Playback Craft Card
        item(key = "playback_craft_card", contentType = "playback_craft_card") {
            PlaybackCraftCard(
                playbackState = playbackState,
                settings = settings,
                actions = actions
            )
        }
    }
}

@Composable
private fun AudioLabHeader(eqEnabled: Boolean) {
    val colorScheme = MaterialTheme.colorScheme
    val pillShape = remember { PixelCornerShape(cornerSize = 6.dp, stepSize = 2.dp) }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = "Audio Lab",
                style = MaterialTheme.typography.headlineLarge.copy(fontWeight = FontWeight.Bold),
                color = colorScheme.onSurface
            )
            Text(
                text = "Hardware DSP & turntable deck calibration",
                style = MaterialTheme.typography.bodySmall,
                color = colorScheme.onSurfaceVariant
            )
        }

        Box(
            modifier = Modifier
                .clip(pillShape)
                .background(if (eqEnabled) colorScheme.primaryContainer else colorScheme.surfaceContainerHigh)
                .pixelBevelBorder(
                    borderColor = if (eqEnabled) colorScheme.primary.copy(alpha = 0.6f) else colorScheme.outlineVariant.copy(alpha = 0.5f),
                    cornerSize = 6.dp,
                    stepSize = 2.dp,
                    borderWidth = 1.dp
                )
                .padding(horizontal = 10.dp, vertical = 6.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .background(if (eqEnabled) colorScheme.primary else colorScheme.outline)
                )
                Text(
                    text = if (eqEnabled) "DSP ON" else "DIRECT",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = if (eqEnabled) colorScheme.onPrimaryContainer else colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun VerticalEqFader(
    band: EqBand,
    enabled: Boolean,
    hapticsEnabled: Boolean,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val colorScheme = MaterialTheme.colorScheme
    val haptics = LocalHapticFeedback.current
    var trackHeightPx by remember { mutableFloatStateOf(1f) }
    val activeColor = if (enabled) colorScheme.primary else colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
    val trackColor = colorScheme.surfaceContainerHighest

    val formattedDb = remember(band.levelDb) {
        val rounded = (band.levelDb * 2f).roundToInt() / 2f
        val prefix = if (rounded > 0f) "+" else ""
        "$prefix${String.format(Locale.ROOT, "%.1f", rounded)}"
    }

    Column(
        modifier = modifier.padding(horizontal = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = formattedDb,
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = FontWeight.Bold,
                fontSize = 9.sp
            ),
            color = if (enabled) colorScheme.onSurface else colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
            maxLines = 1
        )

        Box(
            modifier = Modifier
                .width(42.dp)
                .height(148.dp)
                .onSizeChanged { trackHeightPx = it.height.toFloat().coerceAtLeast(1f) }
                .pointerInput(enabled, band.index) {
                    if (!enabled) return@pointerInput
                    detectTapGestures(
                        onDoubleTap = {
                            if (hapticsEnabled) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onValueChange(0f)
                        },
                        onTap = { offset ->
                            val norm = 1f - (offset.y / trackHeightPx).coerceIn(0f, 1f)
                            val db = ((norm * 24f - 12f) * 2f).roundToInt() / 2f
                            if (hapticsEnabled) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onValueChange(db.coerceIn(-12f, 12f))
                        }
                    )
                }
                .pointerInput(enabled, band.index) {
                    if (!enabled) return@pointerInput
                    detectVerticalDragGestures { change, _ ->
                        change.consume()
                        val norm = 1f - (change.position.y / trackHeightPx).coerceIn(0f, 1f)
                        val rawDb = norm * 24f - 12f
                        val snapped = if (abs(rawDb) < 0.45f) 0f else (rawDb * 2f).roundToInt() / 2f
                        onValueChange(snapped.coerceIn(-12f, 12f))
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val centerX = size.width / 2f
                val padV = 14.dp.toPx()
                val usableH = size.height - padV * 2f
                val midY = padV + usableH / 2f
                val railW = 6.dp.toPx()

                // Recessed ruler tick marks (-12, -6, 0, +6, +12 dB)
                listOf(0f, 0.25f, 0.5f, 0.75f, 1f).forEach { frac ->
                    val ty = padV + frac * usableH
                    val isZero = frac == 0.5f
                    val tickInner = 7.dp.toPx()
                    val tickOuter = if (isZero) 14.dp.toPx() else 11.dp.toPx()
                    val tickColor = if (isZero) colorScheme.outline.copy(alpha = 0.8f) else colorScheme.outlineVariant.copy(alpha = 0.6f)
                    val tickW = if (isZero) 2f else 1.2f
                    drawLine(tickColor, Offset(centerX - tickOuter, ty), Offset(centerX - tickInner, ty), tickW)
                    drawLine(tickColor, Offset(centerX + tickInner, ty), Offset(centerX + tickOuter, ty), tickW)
                }

                // Crisp square recessed rail
                drawRect(
                    color = trackColor,
                    topLeft = Offset(centerX - railW / 2f, padV),
                    size = Size(railW, usableH)
                )

                val norm = ((band.levelDb + 12f) / 24f).coerceIn(0f, 1f)
                val thumbY = padV + (1f - norm) * usableH

                // Active gain fill from 0dB center line
                val topY = minOf(midY, thumbY)
                val fillH = abs(thumbY - midY)
                if (fillH > 1f) {
                    drawRect(
                        color = activeColor,
                        topLeft = Offset(centerX - railW / 2f, topY),
                        size = Size(railW, fillH)
                    )
                }

                // Crisp square Braun/TE pixel fader cap (opaque, never shows rail behind!)
                val capW = 28.dp.toPx()
                val capH = 14.dp.toPx()
                // Shadow
                drawRect(
                    color = Color.Black.copy(alpha = 0.34f),
                    topLeft = Offset(centerX - capW / 2f + 1.dp.toPx(), thumbY - capH / 2f + 2.dp.toPx()),
                    size = Size(capW, capH)
                )
                // Solid matte body
                drawRect(
                    color = if (enabled) colorScheme.surfaceContainerHighest else colorScheme.surfaceContainer,
                    topLeft = Offset(centerX - capW / 2f, thumbY - capH / 2f),
                    size = Size(capW, capH)
                )
                // Top bevel highlight
                drawLine(
                    color = Color.White.copy(alpha = if (enabled) 0.25f else 0.08f),
                    start = Offset(centerX - capW / 2f + 2.dp.toPx(), thumbY - capH / 2f + 1.5.dp.toPx()),
                    end = Offset(centerX + capW / 2f - 2.dp.toPx(), thumbY - capH / 2f + 1.5.dp.toPx()),
                    strokeWidth = 1.5f
                )
                // Crisp square outline
                drawRect(
                    color = if (enabled) activeColor else colorScheme.outlineVariant,
                    topLeft = Offset(centerX - capW / 2f, thumbY - capH / 2f),
                    size = Size(capW, capH),
                    style = Stroke(width = 1.5.dp.toPx())
                )
                // Glowing center pixel index LED bar
                drawRect(
                    color = if (enabled) activeColor else colorScheme.onSurfaceVariant.copy(alpha = 0.35f),
                    topLeft = Offset(centerX - 8.dp.toPx(), thumbY - 1.5.dp.toPx()),
                    size = Size(16.dp.toPx(), 3.dp.toPx())
                )
            }
        }

        Text(
            text = band.label.uppercase(),
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = FontWeight.Medium,
                fontSize = 8.sp
            ),
            color = colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Clip
        )
    }
}

@Composable
private fun AnalogCalibrationCard(
    playbackState: PlaybackState,
    settings: TurntableSettings,
    actions: PlatterActions
) {
    val colorScheme = MaterialTheme.colorScheme
    val haptics = LocalHapticFeedback.current
    val effectiveRpm = playbackState.rpmSpeed.rpm * (1f + playbackState.pitchPercent / 100f)
    val cardShape = remember { PixelCornerShape(cornerSize = 10.dp, stepSize = 2.dp) }
    val innerShape = remember { PixelCornerShape(cornerSize = 8.dp, stepSize = 2.dp) }
    val iconShape = remember { PixelCornerShape(cornerSize = 6.dp, stepSize = 2.dp) }
    val chipShape = remember { PixelCornerShape(cornerSize = 6.dp, stepSize = 2.dp) }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(cardShape)
            .background(colorScheme.surfaceContainerLow)
            .pixelBevelBorder(
                borderColor = colorScheme.outlineVariant.copy(alpha = 0.7f),
                cornerSize = 10.dp,
                stepSize = 2.dp,
                borderWidth = 1.5.dp
            )
            .padding(18.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(iconShape)
                        .background(colorScheme.secondaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    PixelIcon(
                        icon = PlatterIcon.SPEED,
                        contentDescription = null,
                        tint = colorScheme.onSecondaryContainer,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Column {
                    Text(
                        text = "Turntable Calibration",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = colorScheme.onSurface
                    )
                    Text(
                        text = "Platter drive speed, pitch & analog warmth",
                        style = MaterialTheme.typography.bodySmall,
                        color = colorScheme.onSurfaceVariant
                    )
                }
            }

            // Connected 33⅓ vs 45 RPM toggle group
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(innerShape)
                    .background(colorScheme.surfaceContainerHighest)
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                RpmSpeed.entries.forEach { speed ->
                    val selected = playbackState.rpmSpeed == speed
                    val bg by animateColorAsState(
                        targetValue = if (selected) colorScheme.primary else Color.Transparent,
                        animationSpec = tween(180),
                        label = "rpm_bg"
                    )
                    val fg by animateColorAsState(
                        targetValue = if (selected) colorScheme.onPrimary else colorScheme.onSurfaceVariant,
                        animationSpec = tween(180),
                        label = "rpm_fg"
                    )
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(chipShape)
                            .background(bg)
                            .clickable {
                                if (settings.hapticsEnabled) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                actions.onSetRpmSpeed(speed)
                            }
                            .padding(vertical = 11.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = speed.label.uppercase(),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 10.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                            ),
                            color = fg
                        )
                    }
                }
            }

            // Pitch Fader (-8.0% to +8.0%)
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Pitch Fader",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = colorScheme.onSurface
                        )
                        val sign = if (playbackState.pitchPercent > 0.04f) "+" else ""
                        Text(
                            text = "${String.format(Locale.ROOT, "%.2f", effectiveRpm)} RPM · $sign${
                                String.format(Locale.ROOT, "%.1f", playbackState.pitchPercent)
                            }%",
                            style = MaterialTheme.typography.labelSmall,
                            color = colorScheme.primary
                        )
                    }

                    Box(
                        modifier = Modifier
                            .clip(chipShape)
                            .background(
                                if (abs(playbackState.pitchPercent) > 0.05f) colorScheme.primaryContainer
                                else colorScheme.surfaceContainerHighest
                            )
                            .clickable(enabled = abs(playbackState.pitchPercent) > 0.05f) {
                                if (settings.hapticsEnabled) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                actions.onResetPitch()
                            }
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            PixelIcon(
                                icon = PlatterIcon.REFRESH,
                                contentDescription = "Reset pitch",
                                tint = if (abs(playbackState.pitchPercent) > 0.05f) colorScheme.onPrimaryContainer else colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = "0.0%",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, fontWeight = FontWeight.Bold),
                                color = if (abs(playbackState.pitchPercent) > 0.05f) colorScheme.onPrimaryContainer else colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .pointerInput(Unit) {
                            detectTapGestures(
                                onDoubleTap = {
                                    if (settings.hapticsEnabled) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    actions.onResetPitch()
                                }
                            )
                        }
                ) {
                    PixelSlider(
                        value = playbackState.pitchPercent,
                        onValueChange = { value ->
                            val snapped = if (abs(value) < 0.18f) 0f else (value * 10f).roundToInt() / 10f
                            actions.onSetPitchPercent(snapped.coerceIn(-8f, 8f))
                        },
                        valueRange = -8f..8f
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    listOf("-8%", "-4%", "0%", "+4%", "+8%").forEach { tick ->
                        Text(
                            text = tick,
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.5.sp),
                            color = if (tick == "0%") colorScheme.onSurface else colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                        )
                    }
                }
            }

            // Vinyl Surface Warmth (Crackle)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(innerShape)
                    .background(colorScheme.surfaceContainer)
                    .pixelBevelBorder(
                        borderColor = colorScheme.outlineVariant.copy(alpha = 0.5f),
                        cornerSize = 8.dp,
                        stepSize = 2.dp,
                        borderWidth = 1.dp
                    )
                    .padding(14.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            PixelIcon(
                                icon = PlatterIcon.CRACKLE,
                                contentDescription = null,
                                tint = if (settings.vinylCrackleEnabled) colorScheme.primary else colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                            Column {
                                Text(
                                    text = "Vinyl Surface Warmth",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = colorScheme.onSurface
                                )
                                Text(
                                    text = "Subtle procedural dust & groove floor",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        PixelSwitch(
                            checked = settings.vinylCrackleEnabled,
                            onCheckedChange = {
                                if (settings.hapticsEnabled) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                actions.onSetVinylCrackleEnabled(it)
                            }
                        )
                    }

                    AnimatedVisibility(visible = settings.vinylCrackleEnabled) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Warmth level",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = "${(settings.vinylCrackleLevel * 100f).roundToInt()}%",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = colorScheme.primary
                                )
                            }
                            PixelSlider(
                                value = settings.vinylCrackleLevel,
                                onValueChange = actions.onSetVinylCrackleLevel,
                                valueRange = 0f..1f
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PlaybackCraftCard(
    playbackState: PlaybackState,
    settings: TurntableSettings,
    actions: PlatterActions
) {
    val colorScheme = MaterialTheme.colorScheme
    val haptics = LocalHapticFeedback.current
    val timerOptions = listOf<Int?>(null, 15, 30, 45, 60)
    val cardShape = remember { PixelCornerShape(cornerSize = 10.dp, stepSize = 2.dp) }
    val iconShape = remember { PixelCornerShape(cornerSize = 6.dp, stepSize = 2.dp) }
    val chipShape = remember { PixelCornerShape(cornerSize = 6.dp, stepSize = 2.dp) }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(cardShape)
            .background(colorScheme.surfaceContainerLow)
            .pixelBevelBorder(
                borderColor = colorScheme.outlineVariant.copy(alpha = 0.7f),
                cornerSize = 10.dp,
                stepSize = 2.dp,
                borderWidth = 1.5.dp
            )
            .padding(18.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(iconShape)
                        .background(colorScheme.tertiaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    PixelIcon(
                        icon = PlatterIcon.AUDIO_LAB,
                        contentDescription = null,
                        tint = colorScheme.onTertiaryContainer,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Column {
                    Text(
                        text = "Playback Craft",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = colorScheme.onSurface
                    )
                    Text(
                        text = "Transitions & automatic shutoff",
                        style = MaterialTheme.typography.bodySmall,
                        color = colorScheme.onSurfaceVariant
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    PixelIcon(
                        icon = PlatterIcon.SPARKLES,
                        contentDescription = null,
                        tint = colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                    Column {
                        Text(
                            text = "Gapless Playback",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = colorScheme.onSurface
                        )
                        Text(
                            text = "Preserve uninterrupted live & concept albums",
                            style = MaterialTheme.typography.bodySmall,
                            color = colorScheme.onSurfaceVariant
                        )
                    }
                }
                Spacer(modifier = Modifier.width(8.dp))
                PixelSwitch(
                    checked = settings.gaplessEnabled,
                    onCheckedChange = actions.onSetGaplessEnabled
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Crossfade",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = colorScheme.onSurface
                    )
                    Text(
                        text = if (settings.crossfadeSeconds == 0) "OFF" else "${settings.crossfadeSeconds}S",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = if (settings.crossfadeSeconds > 0) colorScheme.primary else colorScheme.onSurfaceVariant
                    )
                }
                PixelSlider(
                    value = settings.crossfadeSeconds.toFloat(),
                    onValueChange = { actions.onSetCrossfadeSeconds(it.roundToInt().coerceIn(0, 12)) },
                    valueRange = 0f..12f,
                    steps = 11
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        PixelIcon(
                            icon = PlatterIcon.MOON,
                            contentDescription = null,
                            tint = if (playbackState.sleepTimerRemainingMs != null) colorScheme.primary else colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Sleep Timer",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = colorScheme.onSurface
                        )
                    }

                    playbackState.sleepTimerRemainingMs?.let { remainingMs ->
                        Box(
                            modifier = Modifier
                                .clip(chipShape)
                                .background(colorScheme.primaryContainer)
                                .padding(horizontal = 9.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = formatCountdown(remainingMs),
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = colorScheme.onPrimaryContainer
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val remainingMinutes = playbackState.sleepTimerRemainingMs?.let {
                        ((it + 59_999L) / 60_000L).toInt()
                    }
                    timerOptions.forEach { minutes ->
                        val isSelected = if (minutes == null) {
                            playbackState.sleepTimerRemainingMs == null
                        } else {
                            remainingMinutes != null && abs(remainingMinutes - minutes) <= 1
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(chipShape)
                                .background(if (isSelected) colorScheme.primary else colorScheme.surfaceContainerHighest)
                                .pixelBevelBorder(
                                    borderColor = if (isSelected) colorScheme.primary else colorScheme.outlineVariant.copy(alpha = 0.5f),
                                    cornerSize = 6.dp,
                                    stepSize = 2.dp,
                                    borderWidth = 1.dp
                                )
                                .clickable {
                                    if (settings.hapticsEnabled) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    actions.onSetSleepTimer(minutes)
                                }
                                .padding(vertical = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = if (minutes == null) "OFF" else "${minutes}M",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 9.sp,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                ),
                                color = if (isSelected) colorScheme.onPrimary else colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        }
    }
}
