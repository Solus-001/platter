package dev.platter.vinyl.ui.turntable

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import dev.platter.vinyl.model.DemoCrateData
import dev.platter.vinyl.model.PixelStyle
import dev.platter.vinyl.model.PlatterActions
import dev.platter.vinyl.model.PlinthStyle
import dev.platter.vinyl.model.RepeatMode
import dev.platter.vinyl.model.RpmSpeed
import dev.platter.vinyl.model.ThemeSource
import dev.platter.vinyl.model.TurntableSettings
import dev.platter.vinyl.model.VinylMaterial
import dev.platter.vinyl.ui.theme.PlatterTheme

@Preview(name = "Turntable Deck · Catppuccin Mocha", widthDp = 412, heightDp = 915, showBackground = true)
@Composable
fun TurntableDeckDarkPreview() {
    val base = DemoCrateData.initialPlaybackState()
    val midnightAlbum = DemoCrateData.albums[1]
    val track = midnightAlbum.tracks.first()
    val playback = base.copy(
        currentTrack = track,
        queue = midnightAlbum.tracks,
        currentIndex = 0,
        isPlaying = true,
        positionMs = 112_000L,
        durationMs = track.durationMs,
        rpmSpeed = RpmSpeed.RPM_33,
        repeatMode = RepeatMode.ALL,
        lyrics = DemoCrateData.lyricsForTrack(track.id),
        activeArtworkSeedColorArgb = midnightAlbum.vibrantColorArgb
    )
    val settings = TurntableSettings(
        themeSource = ThemeSource.CATPPUCCIN_MOCHA,
        vinylMaterial = VinylMaterial.ALBUM_SPLATTER,
        plinthStyle = PlinthStyle.BRUSHED_GRAPHITE,
        pixelStyle = PixelStyle.HI_BIT_64,
        vinylCrackleEnabled = true,
        showStrobeDots = true,
        showAudioBadges = true
    )
    PlatterTheme(settings = settings, artworkSeedColorArgb = playback.activeArtworkSeedColorArgb) {
        TurntableDeckScreen(
            playbackState = playback,
            settings = settings,
            onCollapse = {},
            onOpenQueue = {},
            actions = PlatterActions()
        )
    }
}

@Preview(name = "Turntable Deck · Gruvbox Light", widthDp = 412, heightDp = 915, showBackground = true)
@Composable
fun TurntableDeckLightPreview() {
    val base = DemoCrateData.initialPlaybackState()
    val playback = base.copy(
        isPlaying = true,
        positionMs = 76_000L,
        rpmSpeed = RpmSpeed.RPM_33,
        shuffleEnabled = true
    )
    val settings = TurntableSettings(
        themeSource = ThemeSource.GRUVBOX_LIGHT,
        vinylMaterial = VinylMaterial.CLASSIC_BLACK,
        plinthStyle = PlinthStyle.WARM_WALNUT,
        pixelStyle = PixelStyle.HI_BIT_64,
        showStrobeDots = true,
        showAudioBadges = true
    )
    PlatterTheme(settings = settings, artworkSeedColorArgb = playback.activeArtworkSeedColorArgb) {
        TurntableDeckScreen(
            playbackState = playback,
            settings = settings,
            onCollapse = {},
            onOpenQueue = {},
            actions = PlatterActions()
        )
    }
}

@Preview(name = "Sleeve Back Lyrics · Tokyo Night", widthDp = 412, heightDp = 915, showBackground = true)
@Composable
fun TurntableLyricsFlipPreview() {
    val base = DemoCrateData.initialPlaybackState()
    val playback = base.copy(
        isPlaying = true,
        positionMs = 78_000L,
        rpmSpeed = RpmSpeed.RPM_33,
        lyrics = DemoCrateData.lyricsForTrack(base.currentTrack!!.id)
    )
    val settings = TurntableSettings(
        themeSource = ThemeSource.TOKYO_NIGHT,
        vinylMaterial = VinylMaterial.MIDNIGHT_BLUE,
        plinthStyle = PlinthStyle.DYNAMIC_SURFACE,
        pixelStyle = PixelStyle.HI_BIT_64,
        showStrobeDots = true,
        showAudioBadges = true
    )
    PlatterTheme(settings = settings, artworkSeedColorArgb = playback.activeArtworkSeedColorArgb) {
        TurntableDeckScreen(
            playbackState = playback,
            settings = settings,
            onCollapse = {},
            onOpenQueue = {},
            actions = PlatterActions(),
            initialFlipped = true
        )
    }
}

@Preview(name = "Mini Turntable Bar (Mocha & Latte)", widthDp = 412, heightDp = 240, showBackground = true)
@Composable
fun MiniTurntableBarPreview() {
    val playback = DemoCrateData.initialPlaybackState().copy(
        isPlaying = true,
        positionMs = 94_000L
    )
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        val mochaSettings = TurntableSettings(
            themeSource = ThemeSource.CATPPUCCIN_MOCHA,
            vinylMaterial = VinylMaterial.TRANSLUCENT_AMBER,
            pixelStyle = PixelStyle.HI_BIT_64
        )
        PlatterTheme(settings = mochaSettings, artworkSeedColorArgb = playback.activeArtworkSeedColorArgb) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.background)
                    .padding(12.dp)
            ) {
                MiniTurntableBar(
                    playbackState = playback,
                    settings = mochaSettings,
                    onExpand = {},
                    onPlayPause = {},
                    onNext = {}
                )
            }
        }

        val latteSettings = TurntableSettings(
            themeSource = ThemeSource.CATPPUCCIN_LATTE,
            vinylMaterial = VinylMaterial.MIDNIGHT_BLUE,
            pixelStyle = PixelStyle.HI_BIT_64
        )
        PlatterTheme(settings = latteSettings, artworkSeedColorArgb = DemoCrateData.albums[1].vibrantColorArgb) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.background)
                    .padding(12.dp)
            ) {
                MiniTurntableBar(
                    playbackState = playback.copy(
                        currentTrack = DemoCrateData.albums[1].tracks.first(),
                        isPlaying = false,
                        positionMs = 42_000L
                    ),
                    settings = latteSettings,
                    onExpand = {},
                    onPlayPause = {},
                    onNext = {}
                )
            }
        }
    }
}

@Preview(name = "Turntable Deck · Ash Mono", widthDp = 412, heightDp = 915, showBackground = true)
@Composable
fun TurntableDeckAshMonoPreview() {
    val base = DemoCrateData.initialPlaybackState()
    val album = DemoCrateData.albums[4]
    val track = album.tracks.first()
    val playback = base.copy(
        currentTrack = track,
        queue = album.tracks,
        currentIndex = 0,
        isPlaying = true,
        positionMs = 88_000L,
        durationMs = track.durationMs,
        rpmSpeed = RpmSpeed.RPM_33,
        repeatMode = RepeatMode.ALL,
        lyrics = DemoCrateData.lyricsForTrack(track.id),
        activeArtworkSeedColorArgb = album.vibrantColorArgb
    )
    val settings = TurntableSettings(
        themeSource = ThemeSource.ASH_MONO,
        vinylMaterial = VinylMaterial.CLASSIC_BLACK,
        plinthStyle = PlinthStyle.BRUSHED_GRAPHITE,
        pixelStyle = PixelStyle.HI_BIT_64,
        showStrobeDots = true,
        showAudioBadges = true
    )
    PlatterTheme(settings = settings, artworkSeedColorArgb = playback.activeArtworkSeedColorArgb) {
        TurntableDeckScreen(
            playbackState = playback,
            settings = settings,
            onCollapse = {},
            onOpenQueue = {},
            actions = PlatterActions()
        )
    }
}

@Preview(name = "Turntable Deck · Coffee Paper", widthDp = 412, heightDp = 915, showBackground = true)
@Composable
fun TurntableDeckCoffeePaperPreview() {
    val base = DemoCrateData.initialPlaybackState()
    val playback = base.copy(
        isPlaying = true,
        positionMs = 76_000L,
        rpmSpeed = RpmSpeed.RPM_33,
        shuffleEnabled = true
    )
    val settings = TurntableSettings(
        themeSource = ThemeSource.COFFEE_PAPER,
        vinylMaterial = VinylMaterial.CREAM_MARBLE,
        plinthStyle = PlinthStyle.WARM_WALNUT,
        pixelStyle = PixelStyle.HI_BIT_64,
        showStrobeDots = true,
        showAudioBadges = true
    )
    PlatterTheme(settings = settings, artworkSeedColorArgb = playback.activeArtworkSeedColorArgb) {
        TurntableDeckScreen(
            playbackState = playback,
            settings = settings,
            onCollapse = {},
            onOpenQueue = {},
            actions = PlatterActions()
        )
    }
}
