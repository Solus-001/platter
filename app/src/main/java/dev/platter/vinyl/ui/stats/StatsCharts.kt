package dev.platter.vinyl.ui.stats

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.platter.vinyl.model.DayOfWeekStat
import dev.platter.vinyl.model.HourOfDayStat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

internal fun formatListenDuration(ms: Long): String {
    if (ms <= 0L) return "0m"
    val totalMinutes = ms / 60_000L
    val hours = totalMinutes / 60L
    val minutes = totalMinutes % 60L
    return when {
        hours > 0L && minutes > 0L -> "${hours}h ${minutes}m"
        hours > 0L -> "${hours}h"
        totalMinutes > 0L -> "${totalMinutes}m"
        else -> "<1m"
    }
}

internal fun formatShortDate(epochMs: Long): String {
    if (epochMs <= 0L) return "—"
    return SimpleDateFormat("MMM d", Locale.getDefault()).format(Date(epochMs))
}

internal fun formatHourCompact(hour: Int): String {
    val h = hour.coerceIn(0, 23)
    return when (h) {
        0 -> "12a"
        12 -> "12p"
        in 1..11 -> "${h}a"
        else -> "${h - 12}p"
    }
}

/**
 * 7-day Mon–Sun high-bit pixel-stepped bar chart highlighting the most active day.
 */
@Composable
internal fun DayOfWeekPixelBarChart(
    breakdown: List<DayOfWeekStat>,
    peakDayLabel: String,
    modifier: Modifier = Modifier
) {
    val colorScheme = MaterialTheme.colorScheme
    val ordered = remember(breakdown) {
        val byDay = breakdown.associateBy { it.dayOfWeek }
        listOf(
            1 to "Mon",
            2 to "Tue",
            3 to "Wed",
            4 to "Thu",
            5 to "Fri",
            6 to "Sat",
            7 to "Sun"
        ).map { (day, label) ->
            byDay[day] ?: DayOfWeekStat(day, label, label, 0L, 0)
        }
    }
    val maxMs = remember(ordered) { ordered.maxOfOrNull { it.totalListenMs }?.coerceAtLeast(1L) ?: 1L }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(118.dp)
        ) {
            val cols = ordered.size
            val colGap = 10.dp.toPx()
            val colW = (size.width - colGap * (cols - 1)) / cols
            val cellH = 7.dp.toPx()
            val cellGap = 3.dp.toPx()
            val step = cellH + cellGap
            val maxCells = (size.height / step).toInt().coerceAtLeast(4)

            // Subtle baseline
            drawLine(
                color = colorScheme.outlineVariant.copy(alpha = 0.5f),
                start = Offset(0f, size.height),
                end = Offset(size.width, size.height),
                strokeWidth = 1.5f
            )

            ordered.forEachIndexed { idx, stat ->
                val x = idx * (colW + colGap)
                val ratio = (stat.totalListenMs.toFloat() / maxMs.toFloat()).coerceIn(0f, 1f)
                val activeCells = if (stat.totalListenMs <= 0L) 0 else (ratio * maxCells).toInt().coerceAtLeast(1)
                val isPeak = stat.fullLabel.equals(peakDayLabel, ignoreCase = true) ||
                    stat.shortLabel.equals(peakDayLabel, ignoreCase = true)

                for (c in 0 until maxCells) {
                    val cy = size.height - (c + 1) * step + cellGap * 0.4f
                    val filled = c < activeCells
                    val cellColor = when {
                        filled && isPeak -> {
                            if (c == activeCells - 1) colorScheme.tertiary
                            else colorScheme.primary
                        }
                        filled -> {
                            val intensity = 0.36f + (c.toFloat() / maxCells) * 0.34f
                            colorScheme.primary.copy(alpha = intensity)
                        }
                        else -> colorScheme.surfaceContainerHighest.copy(alpha = 0.45f)
                    }
                    drawRect(
                        color = cellColor,
                        topLeft = Offset(x, cy),
                        size = Size(colW, cellH)
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            ordered.forEach { stat ->
                val isPeak = stat.fullLabel.equals(peakDayLabel, ignoreCase = true) ||
                    stat.shortLabel.equals(peakDayLabel, ignoreCase = true)
                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(1.dp)
                ) {
                    Text(
                        text = stat.shortLabel,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = if (isPeak) FontWeight.ExtraBold else FontWeight.Medium,
                            fontSize = 11.sp
                        ),
                        color = if (isPeak) colorScheme.primary else colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = if (stat.totalListenMs > 0L) formatListenDuration(stat.totalListenMs) else "—",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 9.sp,
                            fontFeatureSettings = "tnum"
                        ),
                        color = if (isPeak) colorScheme.onSurface else colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                        maxLines = 1
                    )
                }
            }
        }
    }
}

/**
 * 24-hour time-of-day pixel-stepped activity histogram showing listening rhythm across the day.
 */
@Composable
internal fun HourOfDayPixelChart(
    breakdown: List<HourOfDayStat>,
    peakHour: Int,
    modifier: Modifier = Modifier
) {
    val colorScheme = MaterialTheme.colorScheme
    val ordered = remember(breakdown) {
        val byHour = breakdown.associateBy { it.hour }
        (0..23).map { hour -> byHour[hour] ?: HourOfDayStat(hour, 0L) }
    }
    val maxMs = remember(ordered) { ordered.maxOfOrNull { it.totalListenMs }?.coerceAtLeast(1L) ?: 1L }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(82.dp)
        ) {
            val cols = 24
            val gap = 2.5.dp.toPx()
            val colW = (size.width - gap * (cols - 1)) / cols
            val cellH = 5.dp.toPx()
            val cellGap = 2.dp.toPx()
            val step = cellH + cellGap
            val maxCells = (size.height / step).toInt().coerceAtLeast(4)

            drawLine(
                color = colorScheme.outlineVariant.copy(alpha = 0.45f),
                start = Offset(0f, size.height),
                end = Offset(size.width, size.height),
                strokeWidth = 1f
            )

            ordered.forEachIndexed { hour, stat ->
                val x = hour * (colW + gap)
                val ratio = (stat.totalListenMs.toFloat() / maxMs.toFloat()).coerceIn(0f, 1f)
                val activeCells = if (stat.totalListenMs <= 0L) 0 else (ratio * maxCells).toInt().coerceAtLeast(1)
                val isPeak = hour == peakHour

                for (c in 0 until maxCells) {
                    val cy = size.height - (c + 1) * step + cellGap * 0.4f
                    val filled = c < activeCells
                    val color = when {
                        filled && isPeak -> if (c == activeCells - 1) colorScheme.tertiary else colorScheme.primary
                        filled -> colorScheme.primary.copy(alpha = 0.25f + ratio * 0.45f)
                        else -> colorScheme.surfaceContainerHighest.copy(alpha = 0.30f)
                    }
                    drawRect(
                        color = color,
                        topLeft = Offset(x, cy),
                        size = Size(colW, cellH)
                    )
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 2.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            listOf(0, 6, 12, 18, 23).forEach { hr ->
                Text(
                    text = formatHourCompact(hr),
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 9.5.sp,
                        fontWeight = if (hr == peakHour) FontWeight.Bold else FontWeight.Medium,
                        fontFeatureSettings = "tnum"
                    ),
                    color = if (hr == peakHour) colorScheme.primary else colorScheme.onSurfaceVariant.copy(alpha = 0.78f)
                )
            }
        }
    }
}
