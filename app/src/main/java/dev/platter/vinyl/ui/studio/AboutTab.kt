package dev.platter.vinyl.ui.studio

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.platter.vinyl.model.PlatterMeta
import dev.platter.vinyl.model.TurntableSettings
import dev.platter.vinyl.model.VinylMaterial
import dev.platter.vinyl.ui.theme.PixelCornerShape
import dev.platter.vinyl.ui.theme.PixelIcon
import dev.platter.vinyl.ui.theme.PlatterIcon
import dev.platter.vinyl.ui.theme.pixelBackdropDither
import dev.platter.vinyl.ui.theme.pixelBevelBorder
import dev.platter.vinyl.ui.turntable.PixelArtEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Fine-grained pixel-art About tab celebrating the creator (**Solus D. Monkey**),
 * GitHub profile (`@Solus-001`), and repository (`Solus-001/platter`).
 */
@Composable
internal fun AboutCollectorHeroCard(
    settings: TurntableSettings,
    seedColor: Color
) {
    val colorScheme = MaterialTheme.colorScheme
    val inPreview = LocalInspectionMode.current
    val infiniteTransition = rememberInfiniteTransition(label = "about_crest_spin")
    val spinAngle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 9000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "about_crest_deg"
    )
    val effectiveAngle = if (inPreview || settings.reducedMotion) 0f else spinAngle
    val primaryArgb = seedColor.toArgb()
    val tertiaryArgb = colorScheme.tertiary.toArgb()

    val discBmp: ImageBitmap? = if (inPreview) {
        remember(primaryArgb, tertiaryArgb, settings.vinylMaterial) {
            PixelArtEngine.getOrGenerateVinylDiscBitmap(
                material = settings.vinylMaterial,
                primaryColorArgb = primaryArgb,
                tertiaryColorArgb = tertiaryArgb,
                seed = 101L,
                showStrobeDots = true,
                strobeDotArgb = primaryArgb,
                gridSize = 96
            )
        }
    } else {
        val loaded by produceState<ImageBitmap?>(
            initialValue = null,
            primaryArgb, tertiaryArgb, settings.vinylMaterial
        ) {
            value = withContext(Dispatchers.Default) {
                PixelArtEngine.getOrGenerateVinylDiscBitmap(
                    material = settings.vinylMaterial,
                    primaryColorArgb = primaryArgb,
                    tertiaryColorArgb = tertiaryArgb,
                    seed = 101L,
                    showStrobeDots = true,
                    strobeDotArgb = primaryArgb,
                    gridSize = 96
                )
            }
        }
        loaded
    }

    val cardShape = remember { PixelCornerShape(cornerSize = 12.dp, stepSize = 2.dp) }
    val tagShape = remember { PixelCornerShape(cornerSize = 6.dp, stepSize = 2.dp) }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(cardShape)
            .background(
                Brush.linearGradient(
                    colors = listOf(
                        colorScheme.primaryContainer.copy(alpha = 0.45f),
                        colorScheme.surfaceContainerLow
                    )
                )
            )
            .pixelBackdropDither(colorScheme.primary, alpha = 0.045f, pixelSize = 2.dp)
            .pixelBevelBorder(
                borderColor = colorScheme.primary.copy(alpha = 0.55f),
                highlightColor = Color.White.copy(alpha = 0.22f),
                shadowColor = Color.Black.copy(alpha = 0.30f),
                cornerSize = 12.dp,
                stepSize = 2.dp,
                borderWidth = 1.5.dp
            )
            .padding(20.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Box(
                modifier = Modifier.size(96.dp),
                contentAlignment = Alignment.Center
            ) {
                if (discBmp != null) {
                    Image(
                        bitmap = discBmp,
                        contentDescription = "Platter crest disc",
                        filterQuality = FilterQuality.None,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer { rotationZ = effectiveAngle }
                    )
                }
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(colorScheme.primary),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(colorScheme.surface)
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = PlatterMeta.APP_NAME,
                        style = MaterialTheme.typography.headlineMedium.copy(
                            fontWeight = FontWeight.Bold
                        ),
                        color = colorScheme.onSurface
                    )
                    Box(
                        modifier = Modifier
                            .clip(tagShape)
                            .background(colorScheme.primary)
                            .padding(horizontal = 7.dp, vertical = 3.dp)
                    ) {
                        Text(
                            text = "v${PlatterMeta.VERSION_NAME}",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = colorScheme.onPrimary
                        )
                    }
                }
                Text(
                    text = PlatterMeta.TAGLINE,
                    style = MaterialTheme.typography.bodySmall,
                    color = colorScheme.onSurfaceVariant
                )
                Box(
                    modifier = Modifier
                        .clip(tagShape)
                        .background(colorScheme.surfaceContainerHighest)
                        .pixelBevelBorder(
                            borderColor = colorScheme.outlineVariant.copy(alpha = 0.65f),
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
                        PixelIcon(
                            icon = PlatterIcon.SPARKLES,
                            contentDescription = null,
                            modifier = Modifier.size(12.dp),
                            tint = colorScheme.primary
                        )
                        Text(
                            text = "FIRST MOBILE APP · PRESS 01",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.5.sp),
                            color = colorScheme.onSurface
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun AboutCreatorAndRepoCards() {
    val colorScheme = MaterialTheme.colorScheme
    val uriHandler = LocalUriHandler.current
    val cardShape = remember { PixelCornerShape(cornerSize = 10.dp, stepSize = 2.dp) }
    val iconShape = remember { PixelCornerShape(cornerSize = 6.dp, stepSize = 2.dp) }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Creator card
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
                .padding(16.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .clip(iconShape)
                        .background(colorScheme.primaryContainer)
                        .pixelBevelBorder(
                            borderColor = colorScheme.primary.copy(alpha = 0.45f),
                            cornerSize = 6.dp,
                            stepSize = 2.dp,
                            borderWidth = 1.dp
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    PixelIcon(
                        icon = PlatterIcon.HEADPHONES,
                        contentDescription = null,
                        modifier = Modifier.size(22.dp),
                        tint = colorScheme.onPrimaryContainer
                    )
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "MADE BY",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                        color = colorScheme.primary
                    )
                    Text(
                        text = PlatterMeta.CREATOR_NAME,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = colorScheme.onSurface
                    )
                    Text(
                        text = "Built for local vinyl & crisp pixel craft",
                        style = MaterialTheme.typography.bodySmall,
                        color = colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        // GitHub Profile card
        AboutLinkTile(
            icon = PlatterIcon.GITHUB,
            eyebrow = "GITHUB USER",
            title = "@${PlatterMeta.GITHUB_USERNAME}",
            subtitle = PlatterMeta.GITHUB_PROFILE_URL,
            onClick = { runCatching { uriHandler.openUri(PlatterMeta.GITHUB_PROFILE_URL) } }
        )

        // GitHub Repository card
        AboutLinkTile(
            icon = PlatterIcon.VINYL,
            eyebrow = "SOURCE REPOSITORY",
            title = PlatterMeta.GITHUB_REPO_SLUG,
            subtitle = "Source code, releases & issue tracker",
            onClick = { runCatching { uriHandler.openUri(PlatterMeta.GITHUB_REPO_URL) } }
        )
    }
}

@Composable
private fun AboutLinkTile(
    icon: PlatterIcon,
    eyebrow: String,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    val shape = remember { PixelCornerShape(cornerSize = 10.dp, stepSize = 2.dp) }
    val badgeShape = remember { PixelCornerShape(cornerSize = 6.dp, stepSize = 2.dp) }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(colorScheme.surfaceContainerLow)
            .pixelBevelBorder(
                borderColor = colorScheme.outlineVariant.copy(alpha = 0.7f),
                cornerSize = 10.dp,
                stepSize = 2.dp,
                borderWidth = 1.5.dp
            )
            .clickable(onClick = onClick)
            .padding(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(badgeShape)
                    .background(colorScheme.secondaryContainer),
                contentAlignment = Alignment.Center
            ) {
                PixelIcon(
                    icon = icon,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                    tint = colorScheme.onSecondaryContainer
                )
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = eyebrow,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                    color = colorScheme.onSurfaceVariant
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            PixelIcon(
                icon = PlatterIcon.EXTERNAL_LINK,
                contentDescription = "Open link",
                modifier = Modifier.size(18.dp),
                tint = colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
internal fun AboutSpecGridCard() {
    val colorScheme = MaterialTheme.colorScheme
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            SpecTile(
                icon = PlatterIcon.SPEED,
                label = "PLATFORM",
                value = "Android 11–16",
                modifier = Modifier.weight(1f)
            )
            SpecTile(
                icon = PlatterIcon.LOCK_LOCAL,
                label = "AUDIO ENGINE",
                value = "100% Local",
                modifier = Modifier.weight(1f)
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            SpecTile(
                icon = PlatterIcon.STUDIO,
                label = "PALETTES",
                value = "15 Palettes",
                modifier = Modifier.weight(1f)
            )
            SpecTile(
                icon = PlatterIcon.SPARKLES,
                label = "TYPOGRAPHY",
                value = "Pixelify HD",
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun SpecTile(
    icon: PlatterIcon,
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    val colorScheme = MaterialTheme.colorScheme
    val shape = remember { PixelCornerShape(cornerSize = 8.dp, stepSize = 2.dp) }
    Box(
        modifier = modifier
            .clip(shape)
            .background(colorScheme.surfaceContainer)
            .pixelBevelBorder(
                borderColor = colorScheme.outlineVariant.copy(alpha = 0.55f),
                cornerSize = 8.dp,
                stepSize = 2.dp,
                borderWidth = 1.dp
            )
            .padding(14.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                PixelIcon(
                    icon = icon,
                    contentDescription = null,
                    modifier = Modifier.size(14.dp),
                    tint = colorScheme.primary
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.5.sp),
                    color = colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = colorScheme.onSurface,
                maxLines = 1
            )
        }
    }
}
