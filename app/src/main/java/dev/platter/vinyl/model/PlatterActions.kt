package dev.platter.vinyl.model

import androidx.compose.runtime.Immutable

@Immutable
data class PlatterActions(
    // Playback transport
    val onPlayPause: () -> Unit = {},
    val onPlayTrack: (track: Track, queue: List<Track>, startIndex: Int) -> Unit = { _, _, _ -> },
    val onPlayAlbum: (album: AlbumCrate, startIndex: Int) -> Unit = { _, _ -> },
    val onPlayOrdered: (tracks: List<Track>, startIndex: Int) -> Unit = { _, _ -> },
    val onPlayShuffled: (tracks: List<Track>) -> Unit = {},
    val onPlayNext: () -> Unit = {},
    val onPlayPrevious: () -> Unit = {},
    val onSeekTo: (positionMs: Long) -> Unit = {},
    val onScrubPreview: (positionMs: Long) -> Unit = {},
    val onToggleShuffle: () -> Unit = {},
    val onCycleRepeatMode: () -> Unit = {},
    val onSetRpmSpeed: (speed: RpmSpeed) -> Unit = {},
    val onSetPitchPercent: (pitchPercent: Float) -> Unit = {},
    val onResetPitch: () -> Unit = {},
    val onSetSleepTimer: (minutes: Int?) -> Unit = {},

    // Tactile vinyl scratching / cueing
    val onScratchStart: () -> Unit = {},
    val onScratchDelta: (deltaMs: Long) -> Unit = {},
    val onScratchEnd: (resumePlayback: Boolean) -> Unit = {},

    // Queue management
    val onAddToQueue: (track: Track) -> Unit = {},
    val onPlayTrackNext: (track: Track) -> Unit = {},
    val onRemoveFromQueue: (index: Int) -> Unit = {},
    val onMoveQueueItem: (fromIndex: Int, toIndex: Int) -> Unit = { _, _ -> },
    val onClearQueue: () -> Unit = {},
    val onJumpToQueueIndex: (index: Int) -> Unit = {},

    // Library, search, sort, favorites, and crates
    val onSearchQueryChange: (query: String) -> Unit = {},
    val onSetSortOption: (option: SortOption) -> Unit = {},
    val onToggleSortDirection: () -> Unit = {},
    val onRescanLibrary: () -> Unit = {},
    val onToggleFavorite: (trackId: Long) -> Unit = {},
    val onCreateCrate: (name: String, description: String) -> Unit = { _, _ -> },
    val onRenameCrate: (crateId: Long, name: String, description: String) -> Unit = { _, _, _ -> },
    val onDeleteCrate: (crateId: Long) -> Unit = {},
    val onAddTrackToCrate: (crateId: Long, trackId: Long) -> Unit = { _, _ -> },
    val onRemoveTrackFromCrate: (crateId: Long, trackId: Long) -> Unit = { _, _ -> },
    val onPlayCrate: (crate: UserCrate, startIndex: Int) -> Unit = { _, _ -> },

    // Permissions & demo crate mode
    val onRequestAudioPermission: () -> Unit = {},
    val onPermissionResult: (granted: Boolean) -> Unit = {},
    val onToggleDemoCrates: (enabled: Boolean) -> Unit = {},
    val onLoadDemoCrates: () -> Unit = {},

    // Appearance & turntable settings
    val onSetThemeSource: (source: ThemeSource) -> Unit = {},
    val onSetDarkMode: (mode: DarkModePreference) -> Unit = {},
    val onSetVinylMaterial: (material: VinylMaterial) -> Unit = {},
    val onSetPlinthStyle: (style: PlinthStyle) -> Unit = {},
    val onSetPixelStyle: (style: PixelStyle) -> Unit = {},
    val onSetAutoFetchMissingArtwork: (enabled: Boolean) -> Unit = {},
    val onFetchMissingArtwork: () -> Unit = {},
    val onFetchArtworkForAlbum: (album: AlbumCrate) -> Unit = {},
    val onSetAutoFetchMissingLyrics: (enabled: Boolean) -> Unit = {},
    val onFetchLyricsForCurrentTrack: () -> Unit = {},
    val onSetVinylCrackleEnabled: (enabled: Boolean) -> Unit = {},
    val onSetVinylCrackleLevel: (level: Float) -> Unit = {},
    val onSetGaplessEnabled: (enabled: Boolean) -> Unit = {},
    val onSetCrossfadeSeconds: (seconds: Int) -> Unit = {},
    val onSetHapticsEnabled: (enabled: Boolean) -> Unit = {},
    val onSetReducedMotion: (reduced: Boolean) -> Unit = {},
    val onSetShowStrobeDots: (show: Boolean) -> Unit = {},
    val onSetShowAudioBadges: (show: Boolean) -> Unit = {},

    // Audio / EQ settings
    val onSetEqEnabled: (enabled: Boolean) -> Unit = {},
    val onSelectEqPreset: (preset: EqPreset) -> Unit = {},
    val onSetEqBandLevel: (bandIndex: Int, levelDb: Float) -> Unit = { _, _ -> },
    val onSetBassBoostStrength: (strength: Float) -> Unit = {}
)
