package dev.platter.vinyl.ui.turntable

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.platter.vinyl.model.PlatterActions
import dev.platter.vinyl.model.PlaybackState
import dev.platter.vinyl.model.TurntableSettings
import dev.platter.vinyl.ui.theme.ExactPixelCornerShape
import dev.platter.vinyl.ui.theme.PixelIcon
import dev.platter.vinyl.ui.theme.PlatterIcon
import dev.platter.vinyl.ui.theme.PlatterInstrumentTagStyle
import dev.platter.vinyl.ui.theme.PlatterShapes
import dev.platter.vinyl.ui.theme.PlatterTabularNumberStyle
import dev.platter.vinyl.ui.theme.PlatterTheme
import dev.platter.vinyl.ui.theme.TurntableArtworkImage
import dev.platter.vinyl.ui.theme.formatDuration
import dev.platter.vinyl.ui.theme.pixelBevelBorder

/**
 * Fine-grained pixel [ModalBottomSheet] displaying "Up Next on the Platter" with active
 * pixel indicator, tap-to-jump, reorder up/down buttons, and remove controls.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QueueBottomSheet(
    playbackState: PlaybackState,
    settings: TurntableSettings,
    onDismiss: () -> Unit,
    actions: PlatterActions
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val colorScheme = MaterialTheme.colorScheme
    val ext = PlatterTheme.extendedColors
    val queue = playbackState.queue
    val totalMs = queue.sumOf { it.durationMs.coerceAtLeast(0L) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colorScheme.surfaceContainerLow,
        shape = ExactPixelCornerShape(cornerSize = 18.dp, stepSize = 2.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 560.dp)
                .padding(bottom = 16.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Up Next on the Platter",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = colorScheme.onSurface
                    )
                    Text(
                        text = "${queue.size} ${if (queue.size == 1) "track" else "tracks"} · ${formatDuration(totalMs)}",
                        style = PlatterTabularNumberStyle,
                        color = colorScheme.onSurfaceVariant
                    )
                }
                if (queue.isNotEmpty()) {
                    TextButton(onClick = { actions.onClearQueue() }) {
                        Text("Clear", style = PlatterInstrumentTagStyle)
                    }
                }
                IconButton(onClick = onDismiss) {
                    PixelIcon(
                        icon = PlatterIcon.CLOSE,
                        contentDescription = "Close queue",
                        tint = colorScheme.onSurface,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            HorizontalDivider(
                modifier = Modifier.padding(top = 8.dp),
                color = colorScheme.outline.copy(alpha = 0.4f)
            )

            if (queue.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 48.dp, horizontal = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PixelIcon(
                        icon = PlatterIcon.QUEUE,
                        contentDescription = null,
                        tint = colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                        modifier = Modifier.size(38.dp)
                    )
                    Text(
                        text = "Nothing stacked on the spindle",
                        style = MaterialTheme.typography.titleMedium,
                        color = colorScheme.onSurface
                    )
                    Text(
                        text = "Pick an album or track from your crates to queue it up.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colorScheme.onSurfaceVariant
                    )
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    itemsIndexed(
                        items = queue,
                        key = { idx, t -> "${idx}_${t.id}" },
                        contentType = { _, _ -> "queue_row" }
                    ) { index, track ->
                        val isCurrent = index == playbackState.currentIndex
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(PlatterShapes.medium)
                                .pixelBevelBorder(
                                    borderColor = if (isCurrent) colorScheme.primary.copy(alpha = 0.72f) else colorScheme.outline.copy(alpha = 0.42f),
                                    highlightColor = ext.pixelHighlight,
                                    shadowColor = Color.Black.copy(alpha = 0.22f),
                                    cornerSize = 10.dp,
                                    stepSize = 2.dp,
                                    borderWidth = 1.dp
                                )
                                .clickable { actions.onJumpToQueueIndex(index) },
                            shape = PlatterShapes.medium,
                            color = if (isCurrent) colorScheme.primaryContainer else colorScheme.surfaceContainer
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 10.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    TurntableArtworkImage(
                                        artUri = track.displayArtUri,
                                        title = track.title,
                                        subtitle = track.artist,
                                        seed = track.albumId,
                                        pixelStyle = settings.pixelStyle,
                                        accentColor = colorScheme.primary,
                                        secondaryColor = colorScheme.tertiary,
                                        shape = PlatterShapes.extraSmall,
                                        decodeSizePx = 128,
                                        modifier = Modifier.size(42.dp)
                                    )
                                    if (isCurrent) {
                                        Box(
                                            modifier = Modifier
                                                .size(22.dp)
                                                .background(colorScheme.primary.copy(alpha = 0.92f)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            PixelIcon(
                                                icon = PlatterIcon.EQ,
                                                contentDescription = "Now spinning",
                                                tint = colorScheme.onPrimary,
                                                modifier = Modifier.size(14.dp)
                                            )
                                        }
                                    }
                                }

                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = track.title,
                                            style = MaterialTheme.typography.titleSmall.copy(
                                                fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.SemiBold
                                            ),
                                            color = if (isCurrent) colorScheme.onPrimaryContainer else colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f, fill = false)
                                        )
                                        if (settings.showAudioBadges) {
                                            Text(
                                                text = track.codecLabel,
                                                style = PlatterInstrumentTagStyle,
                                                color = if (isCurrent) colorScheme.primary else colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                    Text(
                                        text = "${track.artist} · ${formatDuration(track.durationMs)}",
                                        style = PlatterTabularNumberStyle,
                                        color = if (isCurrent) {
                                            colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                                        } else {
                                            colorScheme.onSurfaceVariant
                                        },
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }

                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(
                                        onClick = { actions.onMoveQueueItem(index, index - 1) },
                                        enabled = index > 0,
                                        modifier = Modifier.size(32.dp)
                                    ) {
                                        PixelIcon(
                                            icon = PlatterIcon.SORT_ASC,
                                            contentDescription = "Move up",
                                            tint = if (index > 0) colorScheme.onSurface else colorScheme.onSurfaceVariant.copy(alpha = 0.3f),
                                            modifier = Modifier.size(14.dp)
                                        )
                                    }
                                    IconButton(
                                        onClick = { actions.onMoveQueueItem(index, index + 1) },
                                        enabled = index < queue.lastIndex,
                                        modifier = Modifier.size(32.dp)
                                    ) {
                                        PixelIcon(
                                            icon = PlatterIcon.SORT_DESC,
                                            contentDescription = "Move down",
                                            tint = if (index < queue.lastIndex) colorScheme.onSurface else colorScheme.onSurfaceVariant.copy(alpha = 0.3f),
                                            modifier = Modifier.size(14.dp)
                                        )
                                    }
                                    IconButton(
                                        onClick = { actions.onRemoveFromQueue(index) },
                                        modifier = Modifier.size(32.dp)
                                    ) {
                                        PixelIcon(
                                            icon = PlatterIcon.DELETE,
                                            contentDescription = "Remove from queue",
                                            tint = colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(15.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(4.dp))
        }
    }
}
