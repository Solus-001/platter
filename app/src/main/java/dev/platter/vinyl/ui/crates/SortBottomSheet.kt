package dev.platter.vinyl.ui.crates

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.HighQuality
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.SortByAlpha
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import dev.platter.vinyl.ui.theme.PixelCornerShape
import dev.platter.vinyl.ui.theme.PixelIcon
import dev.platter.vinyl.ui.theme.PlatterIcon
import dev.platter.vinyl.ui.theme.pixelBevelBorder
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.platter.vinyl.model.SortCriterion
import dev.platter.vinyl.model.SortDirection
import dev.platter.vinyl.model.SortOption

@Composable
internal fun CompactSortBar(
    sortOption: SortOption,
    resultCountLabel: String,
    onOpenSortSheet: () -> Unit,
    onToggleDirection: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colorScheme = MaterialTheme.colorScheme
    val isDescending = sortOption.direction == SortDirection.DESCENDING

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        // Active sort criterion + label pill (opens full sheet)
        Surface(
            shape = PixelCornerShape(cornerSize = 6.dp, stepSize = 2.dp),
            color = colorScheme.surfaceContainerLow,
            modifier = Modifier
                .weight(1f, fill = false)
                .pixelBevelBorder(
                    borderColor = colorScheme.outlineVariant.copy(alpha = 0.7f),
                    cornerSize = 6.dp,
                    stepSize = 2.dp,
                    borderWidth = 1.dp
                )
                .clip(PixelCornerShape(cornerSize = 6.dp, stepSize = 2.dp))
                .clickable(onClick = onOpenSortSheet)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                PixelIcon(
                    icon = PlatterIcon.SORT,
                    contentDescription = "Sort options",
                    tint = colorScheme.primary,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = "${sortOption.criterion.displayName} · ${sortOption.activeLabel}",
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Spacer(modifier = Modifier.width(8.dp))

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = resultCountLabel,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFeatureSettings = "tnum"
                ),
                color = colorScheme.onSurfaceVariant,
                maxLines = 1
            )

            // One-tap Asc/Desc flip pill button
            Surface(
                shape = PixelCornerShape(cornerSize = 6.dp, stepSize = 2.dp),
                color = colorScheme.primaryContainer.copy(alpha = 0.85f),
                modifier = Modifier
                    .pixelBevelBorder(
                        borderColor = colorScheme.primary.copy(alpha = 0.55f),
                        cornerSize = 6.dp,
                        stepSize = 2.dp,
                        borderWidth = 1.dp
                    )
                    .clip(PixelCornerShape(cornerSize = 6.dp, stepSize = 2.dp))
                    .clickable(onClick = onToggleDirection)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    PixelIcon(
                        icon = if (isDescending) PlatterIcon.SORT_DESC else PlatterIcon.SORT_ASC,
                        contentDescription = if (isDescending) "Switch to ascending" else "Switch to descending",
                        tint = colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(13.dp)
                    )
                    Text(
                        text = if (isDescending) "DESC" else "ASC",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.Bold,
                            fontFeatureSettings = "tnum"
                        ),
                        color = colorScheme.onPrimaryContainer
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SortBottomSheet(
    currentOption: SortOption,
    onDismiss: () -> Unit,
    onSelectSortOption: (SortOption) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val colorScheme = MaterialTheme.colorScheme

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(11.dp))
                            .background(colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SwapVert,
                            contentDescription = null,
                            tint = colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Column {
                        Text(
                            text = "Sort Library",
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            color = colorScheme.onSurface
                        )
                        Text(
                            text = "Applies across albums, tracks, artists & folders",
                            style = MaterialTheme.typography.labelSmall,
                            color = colorScheme.onSurfaceVariant
                        )
                    }
                }
                IconButton(onClick = onDismiss) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Close sort sheet"
                    )
                }
            }

            LazyColumn(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(
                    items = SortCriterion.entries,
                    key = { it.name },
                    contentType = { "sort_criterion" }
                ) { criterion ->
                    val selected = currentOption.criterion == criterion
                    val defaultDir = defaultDirectionFor(criterion)
                    SortCriterionRow(
                        criterion = criterion,
                        selected = selected,
                        activeDirection = if (selected) currentOption.direction else defaultDir,
                        onRowClick = {
                            val next = if (selected) {
                                currentOption.toggledDirection()
                            } else {
                                SortOption(criterion = criterion, direction = defaultDir)
                            }
                            onSelectSortOption(next)
                        },
                        onSelectDirection = { dir ->
                            onSelectSortOption(SortOption(criterion = criterion, direction = dir))
                            onDismiss()
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun SortCriterionRow(
    criterion: SortCriterion,
    selected: Boolean,
    activeDirection: SortDirection,
    onRowClick: () -> Unit,
    onSelectDirection: (SortDirection) -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    val bg by animateColorAsState(
        targetValue = if (selected) colorScheme.primaryContainer.copy(alpha = 0.45f) else colorScheme.surfaceContainer,
        animationSpec = tween(200),
        label = "sort_row_bg"
    )
    Surface(
        shape = PixelCornerShape(cornerSize = 8.dp, stepSize = 2.dp),
        color = bg,
        modifier = Modifier
            .fillMaxWidth()
            .pixelBevelBorder(
                borderColor = if (selected) colorScheme.primary else colorScheme.outlineVariant.copy(alpha = 0.55f),
                cornerSize = 8.dp,
                stepSize = 2.dp,
                borderWidth = if (selected) 1.5.dp else 1.dp
            )
            .clip(PixelCornerShape(cornerSize = 8.dp, stepSize = 2.dp))
            .clickable(onClick = onRowClick)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(if (selected) 10.dp else 0.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = criterionIcon(criterion),
                        contentDescription = null,
                        tint = if (selected) colorScheme.primary else colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                    Column {
                        Text(
                            text = criterion.displayName,
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold
                            ),
                            color = colorScheme.onSurface
                        )
                        if (!selected) {
                            Text(
                                text = "${criterion.descLabel} · ${criterion.ascLabel}",
                                style = MaterialTheme.typography.labelSmall,
                                color = colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                if (selected) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = "Selected",
                        tint = colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            if (selected) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    DirectionPill(
                        label = criterion.descLabel,
                        isSelected = activeDirection == SortDirection.DESCENDING,
                        icon = Icons.Rounded.ArrowDownward,
                        onClick = { onSelectDirection(SortDirection.DESCENDING) },
                        modifier = Modifier.weight(1f)
                    )
                    DirectionPill(
                        label = criterion.ascLabel,
                        isSelected = activeDirection == SortDirection.ASCENDING,
                        icon = Icons.Rounded.ArrowUpward,
                        onClick = { onSelectDirection(SortDirection.ASCENDING) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun DirectionPill(
    label: String,
    isSelected: Boolean,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colorScheme = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (isSelected) colorScheme.primary else colorScheme.surfaceContainerHighest,
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (isSelected) colorScheme.onPrimary else colorScheme.onSurfaceVariant,
                modifier = Modifier.size(14.dp)
            )
            Spacer(modifier = Modifier.width(5.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                ),
                color = if (isSelected) colorScheme.onPrimary else colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

private fun defaultDirectionFor(criterion: SortCriterion): SortDirection = when (criterion) {
    SortCriterion.TITLE, SortCriterion.ARTIST, SortCriterion.ALBUM -> SortDirection.ASCENDING
    else -> SortDirection.DESCENDING
}

private fun criterionIcon(criterion: SortCriterion): ImageVector = when (criterion) {
    SortCriterion.DATE_ADDED -> Icons.Rounded.Schedule
    SortCriterion.DURATION -> Icons.Rounded.Timer
    SortCriterion.TITLE -> Icons.Rounded.SortByAlpha
    SortCriterion.ARTIST -> Icons.Rounded.Person
    SortCriterion.ALBUM -> Icons.Rounded.Album
    SortCriterion.RELEASE_YEAR -> Icons.Rounded.CalendarMonth
    SortCriterion.MOST_PLAYED -> Icons.AutoMirrored.Rounded.TrendingUp
    SortCriterion.BITRATE -> Icons.Rounded.HighQuality
    SortCriterion.FILE_SIZE -> Icons.Rounded.Storage
}
