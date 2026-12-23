package dev.platter.vinyl.ui.navigation

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import dev.platter.vinyl.model.DarkModePreference
import dev.platter.vinyl.model.DemoCrateData
import dev.platter.vinyl.model.EqPreset
import dev.platter.vinyl.model.EqState
import dev.platter.vinyl.model.PixelStyle
import dev.platter.vinyl.model.PlatterActions
import dev.platter.vinyl.model.PlinthStyle
import dev.platter.vinyl.model.ThemeSource
import dev.platter.vinyl.model.TurntableSettings
import dev.platter.vinyl.model.VinylMaterial
import dev.platter.vinyl.model.defaultEqBands
import dev.platter.vinyl.ui.audiolab.AudioLabScreen
import dev.platter.vinyl.ui.crates.ArtistPlaylistsContent
import dev.platter.vinyl.ui.crates.CratesScreen
import dev.platter.vinyl.ui.crates.buildArtistCatalog
import dev.platter.vinyl.ui.stats.StatsScreen
import dev.platter.vinyl.ui.studio.StudioScreen
import dev.platter.vinyl.ui.studio.StudioTab
import dev.platter.vinyl.ui.theme.PlatterTheme

@Preview(name = "Crates Library Dark (Tokyo Night)", widthDp = 412, heightDp = 915, showBackground = true)
@Composable
fun CratesScreenDarkPreview() {
    val settings = TurntableSettings(
        themeSource = ThemeSource.TOKYO_NIGHT,
        darkMode = DarkModePreference.DARK,
        vinylMaterial = VinylMaterial.ALBUM_SPLATTER,
        plinthStyle = PlinthStyle.BRUSHED_GRAPHITE,
        pixelStyle = PixelStyle.HI_BIT_64,
        showAudioBadges = true
    )
    val playbackState = DemoCrateData.initialPlaybackState().copy(isPlaying = true)
    val libraryState = DemoCrateData.initialLibraryState(hasAudioPermission = true)
    PlatterTheme(
        settings = settings,
        artworkSeedColorArgb = playbackState.activeArtworkSeedColorArgb
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background
        ) {
            CratesScreen(
                libraryState = libraryState,
                playbackState = playbackState,
                settings = settings,
                actions = PlatterActions(),
                onRequestAudioPermission = {},
                bottomContentPadding = 28.dp
            )
        }
    }
}

@Preview(name = "Crates Library Light (Catppuccin Latte)", widthDp = 412, heightDp = 915, showBackground = true)
@Composable
fun CratesScreenLightPreview() {
    val settings = TurntableSettings(
        themeSource = ThemeSource.CATPPUCCIN_LATTE,
        darkMode = DarkModePreference.LIGHT,
        vinylMaterial = VinylMaterial.CLASSIC_BLACK,
        plinthStyle = PlinthStyle.SILVER_ALUMINUM,
        pixelStyle = PixelStyle.HI_BIT_64,
        showAudioBadges = true
    )
    val playbackState = DemoCrateData.initialPlaybackState().copy(isPlaying = false)
    val libraryState = DemoCrateData.initialLibraryState(hasAudioPermission = true)
    PlatterTheme(
        settings = settings,
        artworkSeedColorArgb = playbackState.activeArtworkSeedColorArgb
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background
        ) {
            CratesScreen(
                libraryState = libraryState,
                playbackState = playbackState,
                settings = settings,
                actions = PlatterActions(),
                onRequestAudioPermission = {},
                bottomContentPadding = 28.dp
            )
        }
    }
}

@Preview(name = "Stats Dashboard Dark (Gruvbox Dark)", widthDp = 412, heightDp = 915, showBackground = true)
@Composable
fun StatsScreenDarkPreview() {
    val settings = TurntableSettings(
        themeSource = ThemeSource.GRUVBOX_DARK,
        darkMode = DarkModePreference.DARK,
        pixelStyle = PixelStyle.HI_BIT_64
    )
    val playbackState = DemoCrateData.initialPlaybackState()
    val libraryState = DemoCrateData.initialLibraryState(hasAudioPermission = true)
    PlatterTheme(
        settings = settings,
        artworkSeedColorArgb = playbackState.activeArtworkSeedColorArgb
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background
        ) {
            StatsScreen(
                stats = DemoCrateData.demoListeningStats,
                libraryTracks = libraryState.tracks,
                settings = settings,
                actions = PlatterActions(),
                bottomContentPadding = 28.dp
            )
        }
    }
}

@Preview(name = "Stats Dashboard Light (Gruvbox Light)", widthDp = 412, heightDp = 915, showBackground = true)
@Composable
fun StatsScreenLightPreview() {
    val settings = TurntableSettings(
        themeSource = ThemeSource.GRUVBOX_LIGHT,
        darkMode = DarkModePreference.LIGHT,
        pixelStyle = PixelStyle.HI_BIT_64
    )
    val playbackState = DemoCrateData.initialPlaybackState()
    val libraryState = DemoCrateData.initialLibraryState(hasAudioPermission = true)
    PlatterTheme(
        settings = settings,
        artworkSeedColorArgb = playbackState.activeArtworkSeedColorArgb
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background
        ) {
            StatsScreen(
                stats = DemoCrateData.demoListeningStats,
                libraryTracks = libraryState.tracks,
                settings = settings,
                actions = PlatterActions(),
                bottomContentPadding = 28.dp
            )
        }
    }
}

@Preview(name = "Audio Lab (Catppuccin Mocha)", widthDp = 412, heightDp = 915, showBackground = true)
@Composable
fun AudioLabScreenPreview() {
    val settings = TurntableSettings(
        themeSource = ThemeSource.CATPPUCCIN_MOCHA,
        darkMode = DarkModePreference.DARK,
        pixelStyle = PixelStyle.HI_BIT_64,
        vinylCrackleEnabled = true,
        vinylCrackleLevel = 0.32f,
        crossfadeSeconds = 4
    )
    val playbackState = DemoCrateData.initialPlaybackState().copy(
        isPlaying = true,
        pitchPercent = 1.2f,
        sleepTimerRemainingMs = 24L * 60_000L + 15_000L
    )
    val eqState = EqState(
        enabled = true,
        preset = EqPreset.VINYL_WARMTH,
        bands = defaultEqBands(EqPreset.VINYL_WARMTH),
        bassBoostStrength = 0.42f
    )
    PlatterTheme(
        settings = settings,
        artworkSeedColorArgb = playbackState.activeArtworkSeedColorArgb
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background
        ) {
            AudioLabScreen(
                playbackState = playbackState,
                eqState = eqState,
                settings = settings,
                actions = PlatterActions(),
                bottomContentPadding = 28.dp
            )
        }
    }
}

@Preview(name = "Studio Themes (Catppuccin Mocha)", widthDp = 412, heightDp = 915, showBackground = true)
@Composable
fun StudioScreenPreview() {
    val settings = TurntableSettings(
        themeSource = ThemeSource.CATPPUCCIN_MOCHA,
        darkMode = DarkModePreference.DARK,
        vinylMaterial = VinylMaterial.ALBUM_SPLATTER,
        plinthStyle = PlinthStyle.WARM_WALNUT,
        pixelStyle = PixelStyle.HI_BIT_64,
        autoFetchMissingArtwork = true,
        showStrobeDots = true,
        showAudioBadges = true
    )
    val playbackState = DemoCrateData.initialPlaybackState().copy(isPlaying = true)
    PlatterTheme(
        settings = settings,
        artworkSeedColorArgb = playbackState.activeArtworkSeedColorArgb
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background
        ) {
            StudioScreen(
                settings = settings,
                playbackState = playbackState,
                actions = PlatterActions(),
                bottomContentPadding = 28.dp
            )
        }
    }
}

@Preview(name = "About Tab Dark (Rosé Pine)", widthDp = 412, heightDp = 915, showBackground = true)
@Composable
fun AboutTabDarkPreview() {
    val settings = TurntableSettings(
        themeSource = ThemeSource.ROSE_PINE,
        darkMode = DarkModePreference.DARK,
        vinylMaterial = VinylMaterial.ALBUM_SPLATTER,
        plinthStyle = PlinthStyle.BRUSHED_GRAPHITE,
        pixelStyle = PixelStyle.HI_BIT_64
    )
    val playbackState = DemoCrateData.initialPlaybackState().copy(isPlaying = true)
    PlatterTheme(
        settings = settings,
        artworkSeedColorArgb = playbackState.activeArtworkSeedColorArgb
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background
        ) {
            StudioScreen(
                settings = settings,
                playbackState = playbackState,
                actions = PlatterActions(),
                bottomContentPadding = 28.dp,
                initialTab = StudioTab.ABOUT
            )
        }
    }
}

@Preview(name = "Artist Playlists Sheet (Catppuccin Mocha)", widthDp = 412, heightDp = 915, showBackground = true)
@Composable
fun ArtistPlaylistsSheetPreview() {
    val settings = TurntableSettings(
        themeSource = ThemeSource.CATPPUCCIN_MOCHA,
        darkMode = DarkModePreference.DARK,
        vinylMaterial = VinylMaterial.ALBUM_SPLATTER,
        plinthStyle = PlinthStyle.BRUSHED_GRAPHITE,
        pixelStyle = PixelStyle.HI_BIT_64
    )
    val playbackState = DemoCrateData.initialPlaybackState().copy(isPlaying = true)
    val libraryState = DemoCrateData.initialLibraryState(hasAudioPermission = true)
    val catalog = buildArtistCatalog(
        artistName = "Harbor & Reed",
        allTracks = libraryState.tracks,
        allAlbums = libraryState.albums,
        allUserCrates = libraryState.userCrates
    )
    PlatterTheme(
        settings = settings,
        artworkSeedColorArgb = playbackState.activeArtworkSeedColorArgb
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.surfaceContainerLow
        ) {
            ArtistPlaylistsContent(
                catalog = catalog,
                currentTrackId = playbackState.currentTrack?.id,
                isPlaying = playbackState.isPlaying,
                pixelStyle = settings.pixelStyle,
                onPlayOrdered = { _, _ -> },
                onPlayShuffled = {},
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}
