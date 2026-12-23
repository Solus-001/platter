package dev.platter.vinyl.ui.studio

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.platter.vinyl.model.DarkModePreference
import dev.platter.vinyl.model.PixelStyle
import dev.platter.vinyl.model.PlaybackState
import dev.platter.vinyl.model.PlatterActions
import dev.platter.vinyl.model.PlinthStyle
import dev.platter.vinyl.model.ThemeSource
import dev.platter.vinyl.model.TurntableSettings
import dev.platter.vinyl.model.VinylMaterial
import dev.platter.vinyl.ui.theme.HiResBadge
import dev.platter.vinyl.ui.theme.PixelCornerShape
import dev.platter.vinyl.ui.theme.PixelIcon
import dev.platter.vinyl.ui.theme.PixelSwitch
import dev.platter.vinyl.ui.theme.PlatterIcon
import dev.platter.vinyl.ui.theme.pixelBackdropDither
import dev.platter.vinyl.ui.theme.pixelBevelBorder
import dev.platter.vinyl.ui.theme.themePreviewSwatches
import dev.platter.vinyl.ui.turntable.PixelArtEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

enum class StudioTab(val label: String, val icon: PlatterIcon) {
    DECK_AND_THEME("Deck & Theme", PlatterIcon.STUDIO),
    ABOUT("About", PlatterIcon.ABOUT)
}

@Composable
fun StudioScreen(
    settings: TurntableSettings,
    playbackState: PlaybackState,
    actions: PlatterActions,
    bottomContentPadding: Dp = 188.dp,
    initialTab: StudioTab = StudioTab.DECK_AND_THEME,
    modifier: Modifier = Modifier
) {
    val colorScheme = MaterialTheme.colorScheme
    val haptics = LocalHapticFeedback.current
    var previewSpinning by remember { mutableStateOf(true) }
    var activeTab by remember { mutableStateOf(initialTab) }

    val seedColor = playbackState.activeArtworkSeedColorArgb?.let { Color(it) } ?: colorScheme.primary

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = 12.dp,
            bottom = bottomContentPadding
        ),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        // Editorial header + active Ghostty theme pill
        item(key = "studio_header", contentType = "header") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp), modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Studio",
                        style = MaterialTheme.typography.headlineLarge.copy(fontWeight = FontWeight.Bold),
                        color = colorScheme.onSurface
                    )
                    Text(
                        text = if (activeTab == StudioTab.ABOUT) {
                            "Creator notes, repository & specs"
                        } else {
                            "Ghostty themes, deck finish & pixel craft"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = colorScheme.onSurfaceVariant
                    )
                }
                val iconShape = remember { PixelCornerShape(cornerSize = 8.dp, stepSize = 2.dp) }
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(iconShape)
                        .background(colorScheme.primaryContainer)
                        .pixelBevelBorder(
                            borderColor = colorScheme.primary.copy(alpha = 0.5f),
                            cornerSize = 8.dp,
                            stepSize = 2.dp,
                            borderWidth = 1.dp
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    PixelIcon(
                        icon = if (activeTab == StudioTab.ABOUT) PlatterIcon.ABOUT else PlatterIcon.STUDIO,
                        contentDescription = null,
                        tint = colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }

        // Crisp 2-tab pixel segmented switcher: Deck & Theme | About
        item(key = "studio_tabs", contentType = "studio_tabs") {
            val outerShape = remember { PixelCornerShape(cornerSize = 8.dp, stepSize = 2.dp) }
            val segShape = remember { PixelCornerShape(cornerSize = 6.dp, stepSize = 2.dp) }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(outerShape)
                    .background(colorScheme.surfaceContainerHighest)
                    .pixelBevelBorder(
                        borderColor = colorScheme.outlineVariant.copy(alpha = 0.65f),
                        cornerSize = 8.dp,
                        stepSize = 2.dp,
                        borderWidth = 1.dp
                    )
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                StudioTab.entries.forEach { tab ->
                    val selected = tab == activeTab
                    val bg by animateColorAsState(
                        targetValue = if (selected) colorScheme.primary else Color.Transparent,
                        animationSpec = tween(180),
                        label = "studio_tab_bg"
                    )
                    val fg by animateColorAsState(
                        targetValue = if (selected) colorScheme.onPrimary else colorScheme.onSurfaceVariant,
                        animationSpec = tween(180),
                        label = "studio_tab_fg"
                    )
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .clip(segShape)
                            .background(bg)
                            .clickable {
                                if (settings.hapticsEnabled) {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                                activeTab = tab
                            }
                            .padding(vertical = 10.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        PixelIcon(
                            icon = tab.icon,
                            contentDescription = null,
                            tint = fg,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(7.dp))
                        Text(
                            text = tab.label.uppercase(),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 10.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                            ),
                            color = fg
                        )
                    }
                }
            }
        }

        if (activeTab == StudioTab.ABOUT) {
            item(key = "about_hero", contentType = "about_hero") {
                AboutCollectorHeroCard(settings = settings, seedColor = seedColor)
            }
            item(key = "about_links", contentType = "about_links") {
                AboutCreatorAndRepoCards()
            }
            item(key = "about_specs", contentType = "about_specs") {
                AboutSpecGridCard()
            }
            item(key = "about_privacy", contentType = "privacy_seal") {
                LocalPrivacySealCard()
            }
            return@LazyColumn
        }

        // Live Interactive Miniature Pixel Turntable Preview Card
        item(key = "live_preview", contentType = "live_preview") {
            LiveDeckPreviewCard(
                settings = settings,
                playbackState = playbackState,
                seedColor = seedColor,
                spinning = previewSpinning && !settings.reducedMotion,
                onToggleSpin = { previewSpinning = !previewSpinning }
            )
        }

        // Ghostty & Signature Theme Pack Gallery
        item(key = "ghostty_themes", contentType = "ghostty_themes") {
            StudioSectionCard(
                title = "Ghostty & Signature Themes",
                subtitle = "15 handcrafted palettes · active: ${settings.themeSource.displayName}"
            ) {
                val seedArgb = seedColor.toArgb()
                val ghosttyOthers = listOf(
                    ThemeSource.CATPPUCCIN_MACCHIATO,
                    ThemeSource.CATPPUCCIN_FRAPPE,
                    ThemeSource.CATPPUCCIN_LATTE,
                    ThemeSource.GRUVBOX_DARK,
                    ThemeSource.GRUVBOX_LIGHT,
                    ThemeSource.TOKYO_NIGHT,
                    ThemeSource.TOKYO_NIGHT_STORM,
                    ThemeSource.ROSE_PINE,
                    ThemeSource.KANAGAWA,
                    ThemeSource.NORD,
                    ThemeSource.EVERFOREST,
                    ThemeSource.DRACULA,
                    ThemeSource.ASH_MONO,
                    ThemeSource.COFFEE_PAPER
                )
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    // Featured Catppuccin Mocha full-width card
                    ThemeSwatchCard(
                        source = ThemeSource.CATPPUCCIN_MOCHA,
                        selected = settings.themeSource == ThemeSource.CATPPUCCIN_MOCHA,
                        seedArgb = seedArgb,
                        featured = true,
                        onClick = {
                            if (settings.hapticsEnabled) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            actions.onSetThemeSource(ThemeSource.CATPPUCCIN_MOCHA)
                        },
                        modifier = Modifier.fillMaxWidth()
                    )

                    // Balanced 7x2 grid of remaining 14 handcrafted palettes
                    ghosttyOthers.chunked(2).forEach { pair ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            pair.forEach { source ->
                                ThemeSwatchCard(
                                    source = source,
                                    selected = settings.themeSource == source,
                                    seedArgb = seedArgb,
                                    onClick = {
                                        if (settings.hapticsEnabled) {
                                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        }
                                        actions.onSetThemeSource(source)
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }

                    // Adaptive / Dynamic pair
                    Text(
                        text = "DYNAMIC MODES",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                        color = colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 6.dp)
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(ThemeSource.ALBUM_ART_ADAPTIVE, ThemeSource.WALLPAPER_DYNAMIC).forEach { source ->
                            ThemeSwatchCard(
                                source = source,
                                selected = settings.themeSource == source,
                                seedArgb = seedArgb,
                                onClick = {
                                    if (settings.hapticsEnabled) {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    }
                                    actions.onSetThemeSource(source)
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }

        // Pixel Fidelity Selector
        item(key = "pixel_fidelity", contentType = "pixel_fidelity") {
            StudioSectionCard(
                title = "Pixel Fidelity",
                subtitle = "Crisp hi-bit album art and turntable rasterization"
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PixelStyle.entries.forEach { style ->
                        PixelStyleTile(
                            style = style,
                            selected = settings.pixelStyle == style,
                            accentColor = seedColor,
                            onClick = {
                                if (settings.hapticsEnabled) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                actions.onSetPixelStyle(style)
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        // Appearance Mode (active override for dynamic themes)
        item(key = "appearance_mode", contentType = "appearance_mode") {
            val lockedByTheme = settings.themeSource.forcedDark != null
            StudioSectionCard(
                title = "Appearance Mode",
                subtitle = if (lockedByTheme) {
                    "${settings.themeSource.displayName} sets ${if (settings.themeSource.forcedDark == true) "Dark" else "Light"} automatically"
                } else {
                    "Used by Album Art Adaptive & System Dynamic modes"
                }
            ) {
                val outerShape = remember { PixelCornerShape(cornerSize = 8.dp, stepSize = 2.dp) }
                val segShape = remember { PixelCornerShape(cornerSize = 6.dp, stepSize = 2.dp) }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(outerShape)
                        .background(colorScheme.surfaceContainerHighest)
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    DarkModePreference.entries.forEach { mode ->
                        val selected = settings.darkMode == mode
                        val bg by animateColorAsState(
                            targetValue = if (selected) colorScheme.primary else Color.Transparent,
                            animationSpec = tween(180),
                            label = "darkmode_bg"
                        )
                        val fg by animateColorAsState(
                            targetValue = if (selected) colorScheme.onPrimary else colorScheme.onSurfaceVariant,
                            animationSpec = tween(180),
                            label = "darkmode_fg"
                        )
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(segShape)
                                .background(bg)
                                .clickable {
                                    if (settings.hapticsEnabled) {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    }
                                    actions.onSetDarkMode(mode)
                                }
                                .padding(vertical = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = mode.displayName.uppercase(),
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 9.5.sp,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                ),
                                color = fg
                            )
                        }
                    }
                }
            }
        }

        // Vinyl Pressing Material Swatches
        item(key = "vinyl_material", contentType = "vinyl_material") {
            StudioSectionCard(
                title = "Vinyl Pressing Material",
                subtitle = "Choose the resin compound on the platter"
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    VinylMaterial.entries.forEach { material ->
                        val selected = settings.vinylMaterial == material
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier
                                .weight(1f)
                                .clip(PixelCornerShape(8.dp, 2.dp))
                                .clickable {
                                    if (settings.hapticsEnabled) {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    }
                                    actions.onSetVinylMaterial(material)
                                }
                                .padding(vertical = 6.dp, horizontal = 2.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(50.dp)
                                    .clip(CircleShape)
                                    .background(if (selected) colorScheme.primary.copy(alpha = 0.25f) else Color.Transparent)
                                    .padding(3.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                MiniVinylSwatchCanvas(
                                    material = material,
                                    accentColor = seedColor,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                            Text(
                                text = when (material) {
                                    VinylMaterial.CLASSIC_BLACK -> "BLACK"
                                    VinylMaterial.TRANSLUCENT_AMBER -> "AMBER"
                                    VinylMaterial.ALBUM_SPLATTER -> "SPLAT"
                                    VinylMaterial.CREAM_MARBLE -> "MARBLE"
                                    VinylMaterial.MIDNIGHT_BLUE -> "COBALT"
                                },
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    fontSize = 8.5.sp
                                ),
                                color = if (selected) colorScheme.primary else colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Clip
                            )
                        }
                    }
                }
            }
        }

        // Turntable Plinth Finish
        item(key = "plinth_finish", contentType = "plinth_finish") {
            StudioSectionCard(
                title = "Turntable Plinth Finish",
                subtitle = "Chassis surface behind the spinning platter"
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    PlinthStyle.entries.chunked(2).forEach { pair ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            pair.forEach { style ->
                                PlinthFinishTile(
                                    style = style,
                                    selected = settings.plinthStyle == style,
                                    dynamicSurface = colorScheme.surfaceContainerHigh,
                                    onClick = {
                                        if (settings.hapticsEnabled) {
                                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        }
                                        actions.onSetPlinthStyle(style)
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Tactile & Visual Switches
        item(key = "tactile_switches", contentType = "tactile_switches") {
            StudioSectionCard(
                title = "Tactile & Visual Craft",
                subtitle = "Fine-tune physical cues and instrumentation"
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    StudioSwitchRow(
                        icon = PlatterIcon.VINYL,
                        title = "Strobe Speed Dots",
                        subtitle = "Machined pitch ring illumination on platter rim",
                        checked = settings.showStrobeDots,
                        onCheckedChange = actions.onSetShowStrobeDots
                    )
                    StudioSwitchRow(
                        icon = PlatterIcon.SPARKLES,
                        title = "Hi-Res Codec Badges",
                        subtitle = "Show FLAC, sample rate, bit depth & bitrate tags",
                        checked = settings.showAudioBadges,
                        onCheckedChange = actions.onSetShowAudioBadges
                    )
                    StudioSwitchRow(
                        icon = PlatterIcon.SPEED,
                        title = "Turntable Haptic Ticks",
                        subtitle = "Micro detents when scratching, dialing EQ or switching RPM",
                        checked = settings.hapticsEnabled,
                        onCheckedChange = actions.onSetHapticsEnabled
                    )
                    StudioSwitchRow(
                        icon = PlatterIcon.MOON,
                        title = "Reduced Motion",
                        subtitle = "Replace spring physics and continuous spin with calm fades",
                        checked = settings.reducedMotion,
                        onCheckedChange = actions.onSetReducedMotion
                    )
                }
            }
        }

        // Online Missing-Artwork & Lyrics Lookup Card
        item(key = "missing_art_fetch", contentType = "missing_art_fetch") {
            StudioSectionCard(
                title = "Missing Covers & Lyrics",
                subtitle = "100% local audio playback · internet used only for missing covers & lyrics"
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    StudioSwitchRow(
                        icon = PlatterIcon.ART_SEARCH,
                        title = "Auto-Fetch Missing Covers",
                        subtitle = "Look up cover art once for local albums without embedded sleeves, then cache on-device",
                        checked = settings.autoFetchMissingArtwork,
                        onCheckedChange = actions.onSetAutoFetchMissingArtwork
                    )
                    StudioSwitchRow(
                        icon = PlatterIcon.LYRICS,
                        title = "Auto-Fetch Missing Lyrics",
                        subtitle = "Search & download synced lyrics locally when missing",
                        checked = settings.autoFetchMissingLyrics,
                        onCheckedChange = actions.onSetAutoFetchMissingLyrics
                    )
                    val btnShape = remember { PixelCornerShape(cornerSize = 8.dp, stepSize = 2.dp) }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(btnShape)
                            .background(colorScheme.primaryContainer)
                            .pixelBevelBorder(
                                borderColor = colorScheme.primary.copy(alpha = 0.55f),
                                cornerSize = 8.dp,
                                stepSize = 2.dp,
                                borderWidth = 1.dp
                            )
                            .clickable {
                                if (settings.hapticsEnabled) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                actions.onFetchMissingArtwork()
                            }
                            .padding(vertical = 12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            PixelIcon(
                                icon = PlatterIcon.REFRESH,
                                contentDescription = null,
                                tint = colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "REFRESH MISSING COVERS",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = colorScheme.onPrimaryContainer
                            )
                        }
                    }
                }
            }
        }

        // 100% Local Privacy Seal Footer
        item(key = "privacy_seal", contentType = "privacy_seal") {
            LocalPrivacySealCard()
        }
    }
}

@Composable
private fun ThemeSwatchCard(
    source: ThemeSource,
    selected: Boolean,
    seedArgb: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    featured: Boolean = false
) {
    val colorScheme = MaterialTheme.colorScheme
    val swatches = remember(source, seedArgb) { themePreviewSwatches(source, seedArgb) }
    val shape = remember { PixelCornerShape(cornerSize = 8.dp, stepSize = 2.dp) }
    val chipShape = remember { PixelCornerShape(cornerSize = 4.dp, stepSize = 2.dp) }

    val polarityTag = when (source.forcedDark) {
        true -> "DARK"
        false -> "LIGHT"
        null -> "AUTO"
    }

    Box(
        modifier = modifier
            .clip(shape)
            .background(if (selected) colorScheme.primaryContainer.copy(alpha = 0.55f) else colorScheme.surfaceContainer)
            .pixelBevelBorder(
                borderColor = if (selected) colorScheme.primary else colorScheme.outlineVariant.copy(alpha = 0.6f),
                highlightColor = Color.White.copy(alpha = if (selected) 0.25f else 0.12f),
                cornerSize = 8.dp,
                stepSize = 2.dp,
                borderWidth = if (selected) 2.dp else 1.dp
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 11.dp, vertical = 10.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
            // Authentic 4-block pixel palette strip
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(if (featured) 18.dp else 14.dp)
                    .clip(chipShape),
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                swatches.take(4).forEach { swatch ->
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxSize()
                            .background(swatch)
                    )
                }
            }
            // Theme name gets 100% full width (zero truncation for Catppuccin/Tokyo Night variants)
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = source.displayName,
                    style = if (featured) {
                        MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                    } else {
                        MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold)
                    },
                    color = colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = if (featured && source.subtitle.isNotBlank()) {
                            source.subtitle
                        } else {
                            polarityTag
                        },
                        style = if (featured && source.subtitle.isNotBlank()) {
                            MaterialTheme.typography.bodySmall
                        } else {
                            MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp)
                        },
                        color = if (selected) colorScheme.primary else colorScheme.onSurfaceVariant.copy(alpha = 0.78f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    if (selected) {
                        Spacer(modifier = Modifier.width(4.dp))
                        PixelIcon(
                            icon = PlatterIcon.CHECK,
                            contentDescription = "Selected",
                            tint = colorScheme.primary,
                            modifier = Modifier.size(14.dp)
                        )
                    } else if (featured) {
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = polarityTag,
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp),
                            color = colorScheme.onSurfaceVariant.copy(alpha = 0.78f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LiveDeckPreviewCard(
    settings: TurntableSettings,
    playbackState: PlaybackState,
    seedColor: Color,
    spinning: Boolean,
    onToggleSpin: () -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    val inPreview = LocalInspectionMode.current
    val infiniteTransition = rememberInfiniteTransition(label = "studio_preview_spin")
    val spinAngle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 7200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "preview_rotation"
    )
    val effectiveAngle = if (inPreview || !spinning) 0f else spinAngle
    val plinthColors = plinthBrushColors(settings.plinthStyle, colorScheme.surfaceContainerHigh)
    val isDarkPlinth = settings.plinthStyle == PlinthStyle.BRUSHED_GRAPHITE ||
        settings.plinthStyle == PlinthStyle.WARM_WALNUT ||
        (settings.plinthStyle == PlinthStyle.DYNAMIC_SURFACE && (settings.themeSource.forcedDark != false))
    val plinthTextColor = when {
        settings.plinthStyle == PlinthStyle.SILVER_ALUMINUM -> Color(0xFF1F2227)
        isDarkPlinth -> colorScheme.onSurface
        else -> colorScheme.onSurface
    }
    val cardShape = remember { PixelCornerShape(cornerSize = 12.dp, stepSize = 2.dp) }
    val deckShape = remember { PixelCornerShape(cornerSize = 8.dp, stepSize = 2.dp) }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(cardShape)
            .background(Brush.linearGradient(plinthColors))
            .pixelBackdropDither(colorScheme.primary, alpha = 0.04f, pixelSize = 2.dp)
            .pixelBevelBorder(
                borderColor = colorScheme.outlineVariant.copy(alpha = 0.72f),
                highlightColor = Color.White.copy(alpha = 0.22f),
                shadowColor = Color.Black.copy(alpha = 0.34f),
                cornerSize = 12.dp,
                stepSize = 2.dp,
                borderWidth = 1.5.dp
            )
            .clickable(onClick = onToggleSpin)
            .padding(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            BoxWithConstraints(
                modifier = Modifier
                    .size(118.dp)
                    .clip(deckShape)
                    .pixelBevelBorder(
                        borderColor = Color.White.copy(alpha = 0.16f),
                        cornerSize = 8.dp,
                        stepSize = 2.dp,
                        borderWidth = 1.dp
                    )
            ) {
                val discArgb = seedColor.toArgb()
                val tertiaryArgb = colorScheme.tertiary.toArgb()
                val surfaceArgb = colorScheme.surfaceContainerHigh.toArgb()
                val bevelArgb = colorScheme.outlineVariant.toArgb()
                val brassArgb = Color(0xFFD6A85E).toArgb()
                val discGrid = when (settings.pixelStyle) {
                    PixelStyle.CRISP_48 -> 64
                    PixelStyle.HI_BIT_64 -> 88
                    PixelStyle.ULTRA_96 -> 112
                    PixelStyle.ORIGINAL_SMOOTH -> 144
                }
                val discSeed = playbackState.currentTrack?.albumId ?: 1L
                val previewPlinth: ImageBitmap? = if (inPreview) {
                    remember(settings.plinthStyle, surfaceArgb, bevelArgb, discArgb, isDarkPlinth) {
                        PixelArtEngine.getOrGeneratePlinthBitmap(
                            style = settings.plinthStyle,
                            surfaceColorArgb = surfaceArgb,
                            bevelColorArgb = bevelArgb,
                            accentColorArgb = discArgb,
                            isDark = isDarkPlinth,
                            gridSize = 112
                        )
                    }
                } else {
                    val loaded by produceState<ImageBitmap?>(
                        initialValue = null,
                        settings.plinthStyle, surfaceArgb, bevelArgb, discArgb, isDarkPlinth
                    ) {
                        value = withContext(Dispatchers.Default) {
                            PixelArtEngine.getOrGeneratePlinthBitmap(
                                style = settings.plinthStyle,
                                surfaceColorArgb = surfaceArgb,
                                bevelColorArgb = bevelArgb,
                                accentColorArgb = discArgb,
                                isDark = isDarkPlinth,
                                gridSize = 112
                            )
                        }
                    }
                    loaded
                }
                val previewDisc: ImageBitmap? = if (inPreview) {
                    remember(settings.vinylMaterial, discArgb, tertiaryArgb, settings.showStrobeDots, discGrid, discSeed) {
                        PixelArtEngine.getOrGenerateVinylDiscBitmap(
                            material = settings.vinylMaterial,
                            primaryColorArgb = discArgb,
                            tertiaryColorArgb = tertiaryArgb,
                            seed = discSeed,
                            showStrobeDots = settings.showStrobeDots,
                            strobeDotArgb = discArgb,
                            gridSize = discGrid
                        )
                    }
                } else {
                    val loaded by produceState<ImageBitmap?>(
                        initialValue = null,
                        settings.vinylMaterial, discArgb, tertiaryArgb, settings.showStrobeDots, discGrid, discSeed
                    ) {
                        value = withContext(Dispatchers.Default) {
                            PixelArtEngine.getOrGenerateVinylDiscBitmap(
                                material = settings.vinylMaterial,
                                primaryColorArgb = discArgb,
                                tertiaryColorArgb = tertiaryArgb,
                                seed = discSeed,
                                showStrobeDots = settings.showStrobeDots,
                                strobeDotArgb = discArgb,
                                gridSize = discGrid
                            )
                        }
                    }
                    loaded
                }
                val previewTonearm: ImageBitmap? = if (inPreview) {
                    remember(spinning, discArgb, brassArgb) {
                        PixelArtEngine.getOrGenerateTonearmBitmap(
                            armProgressAngleDeg = if (spinning) 29f else 4f,
                            isPlaying = spinning,
                            isNeedleDropped = spinning,
                            accentLedArgb = discArgb,
                            brassAccentArgb = brassArgb,
                            gridSize = 112
                        )
                    }
                } else {
                    val loaded by produceState<ImageBitmap?>(initialValue = null, spinning, discArgb, brassArgb) {
                        value = withContext(Dispatchers.Default) {
                            PixelArtEngine.getOrGenerateTonearmBitmap(
                                armProgressAngleDeg = if (spinning) 29f else 4f,
                                isPlaying = spinning,
                                isNeedleDropped = spinning,
                                accentLedArgb = discArgb,
                                brassAccentArgb = brassArgb,
                                gridSize = 112
                            )
                        }
                    }
                    loaded
                }
                val filter = if (settings.pixelStyle == PixelStyle.ORIGINAL_SMOOTH) FilterQuality.Medium else FilterQuality.None
                val sidePx = constraints.maxWidth.toFloat()
                val centerX = sidePx * 0.46f
                val centerY = sidePx * 0.52f
                val discR = sidePx * 0.402f
                val discDp = maxWidth * 0.804f
                val labelDp = discDp * 0.358f
                val discOffset = IntOffset((centerX - discR).roundToInt(), (centerY - discR).roundToInt())
                val labelOffset = IntOffset((centerX - discR * 0.358f).roundToInt(), (centerY - discR * 0.358f).roundToInt())

                if (previewPlinth != null) {
                    Image(
                        bitmap = previewPlinth,
                        contentDescription = null,
                        contentScale = ContentScale.FillBounds,
                        filterQuality = filter,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                if (previewDisc != null) {
                    Image(
                        bitmap = previewDisc,
                        contentDescription = "Preview vinyl disc",
                        contentScale = ContentScale.FillBounds,
                        filterQuality = filter,
                        modifier = Modifier
                            .offset { discOffset }
                            .size(discDp)
                            .clip(CircleShape)
                            .graphicsLayer { rotationZ = effectiveAngle }
                    )
                }
                Box(
                    modifier = Modifier
                        .offset { labelOffset }
                        .size(labelDp)
                        .clip(CircleShape)
                        .background(seedColor),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize(0.24f)
                            .clip(CircleShape)
                            .background(Color(0xFFECE6DC))
                    )
                }
                if (previewTonearm != null) {
                    Image(
                        bitmap = previewTonearm,
                        contentDescription = null,
                        contentScale = ContentScale.FillBounds,
                        filterQuality = filter,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = "LIVE DECK PREVIEW",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.5.sp),
                    color = plinthTextColor.copy(alpha = 0.72f)
                )
                Text(
                    text = settings.themeSource.displayName,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = plinthTextColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${settings.vinylMaterial.displayName} · ${settings.pixelStyle.displayName}",
                    style = MaterialTheme.typography.bodySmall,
                    color = plinthTextColor.copy(alpha = 0.8f),
                    maxLines = 2
                )
                if (settings.showAudioBadges) {
                    playbackState.currentTrack?.let { track ->
                        HiResBadge(track = track)
                    } ?: HiResBadge(text = "FLAC · 24-bit/96 kHz", isLossless = true)
                }
            }
        }
    }
}

@Composable
private fun StudioSectionCard(
    title: String,
    subtitle: String,
    content: @Composable () -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    val shape = remember { PixelCornerShape(cornerSize = 10.dp, stepSize = 2.dp) }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(colorScheme.surfaceContainerLow)
            .pixelBevelBorder(
                borderColor = colorScheme.outlineVariant.copy(alpha = 0.7f),
                highlightColor = Color.White.copy(alpha = 0.14f),
                shadowColor = Color.Black.copy(alpha = 0.28f),
                cornerSize = 10.dp,
                stepSize = 2.dp,
                borderWidth = 1.5.dp
            )
            .padding(16.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = colorScheme.onSurface
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = colorScheme.onSurfaceVariant
                )
            }
            content()
        }
    }
}

@Composable
private fun PixelStyleTile(
    style: PixelStyle,
    selected: Boolean,
    accentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colorScheme = MaterialTheme.colorScheme
    val shape = remember { PixelCornerShape(cornerSize = 8.dp, stepSize = 2.dp) }
    val innerShape = remember { PixelCornerShape(cornerSize = 4.dp, stepSize = 2.dp) }
    val gridDim = when (style) {
        PixelStyle.CRISP_48 -> 4
        PixelStyle.HI_BIT_64 -> 6
        PixelStyle.ULTRA_96 -> 8
        PixelStyle.ORIGINAL_SMOOTH -> 0
    }
    Box(
        modifier = modifier
            .clip(shape)
            .background(if (selected) colorScheme.primaryContainer.copy(alpha = 0.55f) else colorScheme.surfaceContainer)
            .pixelBevelBorder(
                borderColor = if (selected) colorScheme.primary else colorScheme.outlineVariant.copy(alpha = 0.6f),
                cornerSize = 8.dp,
                stepSize = 2.dp,
                borderWidth = if (selected) 2.dp else 1.dp
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 10.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(innerShape)
                    .background(colorScheme.surfaceContainerHighest),
                contentAlignment = Alignment.Center
            ) {
                if (gridDim == 0) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        drawRect(
                            brush = Brush.linearGradient(
                                colors = listOf(accentColor, colorScheme.tertiary, colorScheme.primaryContainer)
                            )
                        )
                    }
                } else {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val cellW = size.width / gridDim
                        val cellH = size.height / gridDim
                        for (r in 0 until gridDim) {
                            for (c in 0 until gridDim) {
                                val dist = (r + c).toFloat() / (gridDim * 2 - 2).coerceAtLeast(1)
                                val shade = ((r * 7 + c * 13) % 5) / 14f
                                val tint = when {
                                    dist < 0.38f -> accentColor.copy(alpha = (0.95f - shade).coerceIn(0.4f, 1f))
                                    dist < 0.72f -> colorScheme.tertiary.copy(alpha = (0.85f - shade).coerceIn(0.35f, 1f))
                                    else -> colorScheme.primaryContainer.copy(alpha = (0.95f - shade).coerceIn(0.4f, 1f))
                                }
                                drawRect(
                                    color = tint,
                                    topLeft = Offset(c * cellW, r * cellH),
                                    size = Size(cellW + 0.5f, cellH + 0.5f)
                                )
                            }
                        }
                    }
                }
            }
            Text(
                text = when (style) {
                    PixelStyle.HI_BIT_64 -> "64PX"
                    PixelStyle.CRISP_48 -> "48PX"
                    PixelStyle.ULTRA_96 -> "96PX"
                    PixelStyle.ORIGINAL_SMOOTH -> "SMOOTH"
                },
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    fontSize = 9.sp
                ),
                color = if (selected) colorScheme.primary else colorScheme.onSurface,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun PlinthFinishTile(
    style: PlinthStyle,
    selected: Boolean,
    dynamicSurface: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colorScheme = MaterialTheme.colorScheme
    val colors = plinthBrushColors(style, dynamicSurface)
    val shape = remember { PixelCornerShape(cornerSize = 8.dp, stepSize = 2.dp) }
    val swatchShape = remember { PixelCornerShape(cornerSize = 4.dp, stepSize = 2.dp) }
    val label = when (style) {
        PlinthStyle.DYNAMIC_SURFACE -> "Theme Match"
        PlinthStyle.BRUSHED_GRAPHITE -> "Graphite"
        PlinthStyle.WARM_WALNUT -> "Warm Walnut"
        PlinthStyle.SILVER_ALUMINUM -> "Aluminum"
    }

    Box(
        modifier = modifier
            .clip(shape)
            .background(if (selected) colorScheme.primaryContainer.copy(alpha = 0.45f) else colorScheme.surfaceContainer)
            .pixelBevelBorder(
                borderColor = if (selected) colorScheme.primary else colorScheme.outlineVariant.copy(alpha = 0.6f),
                cornerSize = 8.dp,
                stepSize = 2.dp,
                borderWidth = if (selected) 2.dp else 1.dp
            )
            .clickable(onClick = onClick)
            .padding(10.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(28.dp)
                    .clip(swatchShape)
                    .background(Brush.horizontalGradient(colors))
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                    ),
                    color = colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (selected) {
                    PixelIcon(
                        icon = PlatterIcon.CHECK,
                        contentDescription = null,
                        tint = colorScheme.primary,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun StudioSwitchRow(
    icon: PlatterIcon,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    val iconShape = remember { PixelCornerShape(cornerSize = 6.dp, stepSize = 2.dp) }
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .padding(end = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(iconShape)
                    .background(
                        if (checked) colorScheme.primaryContainer.copy(alpha = 0.75f)
                        else colorScheme.surfaceContainerHighest
                    ),
                contentAlignment = Alignment.Center
            ) {
                PixelIcon(
                    icon = icon,
                    contentDescription = null,
                    tint = if (checked) colorScheme.primary else colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
            }
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = colorScheme.onSurface
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = colorScheme.onSurfaceVariant
                )
            }
        }
        PixelSwitch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun LocalPrivacySealCard() {
    val colorScheme = MaterialTheme.colorScheme
    val shape = remember { PixelCornerShape(cornerSize = 10.dp, stepSize = 2.dp) }
    val badgeShape = remember { PixelCornerShape(cornerSize = 6.dp, stepSize = 2.dp) }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(colorScheme.secondaryContainer.copy(alpha = 0.48f))
            .pixelBevelBorder(
                borderColor = colorScheme.secondary.copy(alpha = 0.45f),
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
                    .size(42.dp)
                    .clip(badgeShape)
                    .background(colorScheme.secondary.copy(alpha = 0.18f)),
                contentAlignment = Alignment.Center
            ) {
                PixelIcon(
                    icon = PlatterIcon.LOCK_LOCAL,
                    contentDescription = null,
                    tint = colorScheme.secondary,
                    modifier = Modifier.size(20.dp)
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = "100% Local Audio Playback",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = colorScheme.onSecondaryContainer
                )
                Text(
                    text = "100% local audio playback · internet used only for missing covers & lyrics (cached on-device).",
                    style = MaterialTheme.typography.bodySmall,
                    color = colorScheme.onSecondaryContainer.copy(alpha = 0.85f)
                )
            }
        }
    }
}

@Composable
private fun MiniVinylSwatchCanvas(
    material: VinylMaterial,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    val accentArgb = accentColor.toArgb()
    val tertiaryArgb = MaterialTheme.colorScheme.tertiary.toArgb()
    val inPreview = LocalInspectionMode.current
    val swatchBmp: ImageBitmap? = if (inPreview) {
        remember(material, accentArgb, tertiaryArgb) {
            PixelArtEngine.getOrGenerateVinylDiscBitmap(
                material = material,
                primaryColorArgb = accentArgb,
                tertiaryColorArgb = tertiaryArgb,
                seed = material.ordinal.toLong() + 7L,
                showStrobeDots = false,
                strobeDotArgb = accentArgb,
                gridSize = 56
            )
        }
    } else {
        val loaded by produceState<ImageBitmap?>(initialValue = null, material, accentArgb, tertiaryArgb) {
            value = withContext(Dispatchers.Default) {
                PixelArtEngine.getOrGenerateVinylDiscBitmap(
                    material = material,
                    primaryColorArgb = accentArgb,
                    tertiaryColorArgb = tertiaryArgb,
                    seed = material.ordinal.toLong() + 7L,
                    showStrobeDots = false,
                    strobeDotArgb = accentArgb,
                    gridSize = 56
                )
            }
        }
        loaded
    }
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        if (swatchBmp != null) {
            Image(
                bitmap = swatchBmp,
                contentDescription = material.displayName,
                contentScale = ContentScale.Crop,
                filterQuality = FilterQuality.None,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(CircleShape)
                    .background(Color(0xFF15161B))
            )
        }
        Box(
            modifier = Modifier
                .fillMaxSize(0.32f)
                .clip(CircleShape)
                .background(accentColor),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize(0.28f)
                    .clip(CircleShape)
                    .background(Color(0xFFECE6DC))
            )
        }
    }
}

private fun plinthBrushColors(style: PlinthStyle, dynamicSurface: Color): List<Color> = when (style) {
    PlinthStyle.DYNAMIC_SURFACE -> listOf(dynamicSurface, dynamicSurface.copy(alpha = 0.85f))
    PlinthStyle.BRUSHED_GRAPHITE -> listOf(Color(0xFF282B31), Color(0xFF191B1F))
    PlinthStyle.WARM_WALNUT -> listOf(Color(0xFF5D3A24), Color(0xFF3E2415))
    PlinthStyle.SILVER_ALUMINUM -> listOf(Color(0xFFDADDE2), Color(0xFFBCC2CA))
}
