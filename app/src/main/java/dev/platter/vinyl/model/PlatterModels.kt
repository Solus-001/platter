package dev.platter.vinyl.model

import androidx.compose.runtime.Immutable
import java.util.Locale

@Immutable
data class Track(
    val id: Long,
    val title: String,
    val artist: String,
    val album: String,
    val albumId: Long,
    val durationMs: Long,
    val trackNumber: Int,
    val discNumber: Int = 1,
    val year: Int = 0,
    val contentUri: String,
    val albumArtUri: String? = null,
    val resolvedArtPath: String? = null,
    val remoteArtUrl: String? = null,
    val filePath: String = "",
    val folderName: String = "",
    val mimeType: String = "audio/mpeg",
    val bitrateKbps: Int = 0,
    val sampleRateHz: Int = 44100,
    val bitDepth: Int = 16,
    val fileSizeBytes: Long = 0L,
    val dateAddedSec: Long = 0L,
    val genre: String = "",
    val playCount: Int = 0,
    val isFavorite: Boolean = false,
    val isDemo: Boolean = false
) {
    val isLossless: Boolean
        get() {
            val lowerMime = mimeType.lowercase(Locale.ROOT)
            val lowerPath = filePath.lowercase(Locale.ROOT)
            return lowerMime.contains("flac") ||
                lowerMime.contains("alac") ||
                lowerMime.contains("wav") ||
                lowerMime.contains("aiff") ||
                lowerMime.contains("dsd") ||
                lowerPath.endsWith(".flac") ||
                lowerPath.endsWith(".wav") ||
                lowerPath.endsWith(".aiff") ||
                lowerPath.endsWith(".alac")
        }

    val codecLabel: String
        get() {
            val lowerMime = mimeType.lowercase(Locale.ROOT)
            val lowerPath = filePath.lowercase(Locale.ROOT)
            return when {
                lowerMime.contains("flac") || lowerPath.endsWith(".flac") -> "FLAC"
                lowerMime.contains("alac") || lowerPath.endsWith(".alac") -> "ALAC"
                lowerMime.contains("wav") || lowerPath.endsWith(".wav") -> "WAV"
                lowerMime.contains("aiff") || lowerPath.endsWith(".aiff") -> "AIFF"
                lowerMime.contains("opus") || lowerPath.endsWith(".opus") -> "OPUS"
                lowerMime.contains("ogg") || lowerMime.contains("vorbis") || lowerPath.endsWith(".ogg") -> "OGG"
                lowerMime.contains("mp4") || lowerMime.contains("aac") || lowerMime.contains("m4a") || lowerPath.endsWith(".m4a") -> "AAC"
                lowerMime.contains("mpeg") || lowerPath.endsWith(".mp3") -> "MP3"
                else -> "AUDIO"
            }
        }

    val audioQualityLabel: String
        get() = if (isLossless && sampleRateHz > 0) {
            val khz = if (sampleRateHz % 1000 == 0) {
                "${sampleRateHz / 1000}"
            } else {
                String.format(Locale.ROOT, "%.1f", sampleRateHz / 1000f)
            }
            "$codecLabel · $bitDepth-bit/$khz kHz"
        } else if (bitrateKbps > 0) {
            "$codecLabel · $bitrateKbps kbps"
        } else {
            codecLabel
        }

    val displayArtUri: String?
        get() = resolvedArtPath?.takeIf { it.isNotBlank() }?.let {
            if (it.startsWith("/")) "file://$it" else it
        } ?: albumArtUri?.takeIf { it.isNotBlank() } ?: remoteArtUrl?.takeIf { it.isNotBlank() }
}

@Immutable
data class AlbumCrate(
    val albumId: Long,
    val title: String,
    val artist: String,
    val year: Int = 0,
    val albumArtUri: String? = null,
    val resolvedArtPath: String? = null,
    val remoteArtUrl: String? = null,
    val tracks: List<Track> = emptyList(),
    val dominantColorArgb: Int? = null,
    val vibrantColorArgb: Int? = null
) {
    val displayArtUri: String?
        get() = resolvedArtPath?.takeIf { it.isNotBlank() }?.let {
            if (it.startsWith("/")) "file://$it" else it
        } ?: albumArtUri?.takeIf { it.isNotBlank() } ?: remoteArtUrl?.takeIf { it.isNotBlank() }

    val totalDurationMs: Long
        get() = tracks.sumOf { it.durationMs.coerceAtLeast(0L) }

    val sideATracks: List<Track>
        get() {
            if (tracks.isEmpty()) return emptyList()
            val hasMultipleDiscs = tracks.any { it.discNumber > 1 }
            if (hasMultipleDiscs) {
                return tracks.filter { it.discNumber <= 1 }
            }
            if (tracks.size == 1) return tracks
            val splitIndex = (tracks.size + 1) / 2
            return tracks.subList(0, splitIndex)
        }

    val sideBTracks: List<Track>
        get() {
            if (tracks.isEmpty()) return emptyList()
            val hasMultipleDiscs = tracks.any { it.discNumber > 1 }
            if (hasMultipleDiscs) {
                return tracks.filter { it.discNumber > 1 }
            }
            if (tracks.size == 1) return emptyList()
            val splitIndex = (tracks.size + 1) / 2
            return tracks.subList(splitIndex, tracks.size)
        }
}

@Immutable
data class ArtistCrate(
    val name: String,
    val albumCount: Int,
    val trackCount: Int,
    val coverArtUri: String? = null,
    val tracks: List<Track> = emptyList()
)

@Immutable
data class FolderCrate(
    val path: String,
    val displayName: String,
    val trackCount: Int,
    val coverArtUri: String? = null,
    val tracks: List<Track> = emptyList()
)

@Immutable
data class UserCrate(
    val id: Long,
    val name: String,
    val description: String = "",
    val trackIds: List<Long> = emptyList(),
    val coverArtUri: String? = null,
    val createdAtMs: Long = 0L
)

@Immutable
data class LyricLine(
    val timestampMs: Long,
    val text: String
)

enum class RpmSpeed(val rpm: Float, val label: String) {
    RPM_33(33.333f, "33⅓ RPM"),
    RPM_45(45.0f, "45 RPM")
}

enum class RepeatMode {
    OFF,
    ALL,
    ONE
}

enum class VinylMaterial(val displayName: String) {
    CLASSIC_BLACK("Classic Black"),
    TRANSLUCENT_AMBER("Translucent Amber"),
    ALBUM_SPLATTER("Album Splatter"),
    CREAM_MARBLE("Cream Marble"),
    MIDNIGHT_BLUE("Midnight Blue")
}

enum class PlinthStyle(val displayName: String) {
    DYNAMIC_SURFACE("Dynamic Surface"),
    BRUSHED_GRAPHITE("Brushed Graphite"),
    WARM_WALNUT("Warm Walnut"),
    SILVER_ALUMINUM("Silver Aluminum")
}

enum class ThemeSource(
    val displayName: String,
    val subtitle: String = "",
    val forcedDark: Boolean? = null
) {
    CATPPUCCIN_MOCHA("Catppuccin Mocha", "Soothing pastel dark", true),
    CATPPUCCIN_MACCHIATO("Catppuccin Macchiato", "Velvet midnight pastel", true),
    CATPPUCCIN_FRAPPE("Catppuccin Frappé", "Soft twilight slate", true),
    CATPPUCCIN_LATTE("Catppuccin Latte", "Crisp sunlit pastel", false),
    GRUVBOX_DARK("Gruvbox Dark", "Retro groove amber dark", true),
    GRUVBOX_LIGHT("Gruvbox Light", "Warm parchment groove", false),
    TOKYO_NIGHT("Tokyo Night", "Neon Shibuya midnight", true),
    TOKYO_NIGHT_STORM("Tokyo Night Storm", "Deep electric indigo", true),
    ROSE_PINE("Rosé Pine", "Soho dusk & rose gold", true),
    KANAGAWA("Kanagawa", "Sumi ink & wave indigo", true),
    NORD("Nord", "Arctic frost & slate", true),
    EVERFOREST("Everforest", "Warm woodland moss", true),
    DRACULA("Dracula", "Classic vampire neon", true),
    ASH_MONO("Ash Mono", "Grayish-ash monochrome dark", true),
    COFFEE_PAPER("Coffee Paper", "Aged coffee-stained parchment", false),
    ALBUM_ART_ADAPTIVE("Album Art Adaptive", "Samples spinning cover", null),
    WALLPAPER_DYNAMIC("System Dynamic", "Android 12+ wallpaper", null)
}

enum class DarkModePreference(val displayName: String) {
    SYSTEM("System"),
    DARK("Dark"),
    LIGHT("Light")
}

enum class PixelStyle(val displayName: String, val gridSize: Int) {
    HI_BIT_64("Hi-Bit 64", 64),
    CRISP_48("Crisp 48", 48),
    ULTRA_96("Ultra 96", 96),
    ORIGINAL_SMOOTH("Smooth", 0)
}

enum class SortCriterion(
    val displayName: String,
    val descLabel: String,
    val ascLabel: String
) {
    DATE_ADDED("Date Added", "Newest first", "Oldest first"),
    DURATION("Duration", "Longest first", "Shortest first"),
    TITLE("Title", "Z → A", "A → Z"),
    ARTIST("Artist", "Z → A", "A → Z"),
    ALBUM("Album", "Z → A", "A → Z"),
    RELEASE_YEAR("Release Year", "Newest first", "Oldest first"),
    MOST_PLAYED("Most Played", "Most played", "Least played"),
    BITRATE("Audio Quality", "Highest first", "Lowest first"),
    FILE_SIZE("File Size", "Largest first", "Smallest first")
}

enum class SortDirection(val displayName: String) {
    DESCENDING("Descending"),
    ASCENDING("Ascending")
}

@Immutable
data class SortOption(
    val criterion: SortCriterion = SortCriterion.DATE_ADDED,
    val direction: SortDirection = SortDirection.DESCENDING
) {
    val activeLabel: String
        get() = if (direction == SortDirection.DESCENDING) criterion.descLabel else criterion.ascLabel

    fun toggledDirection(): SortOption = copy(
        direction = if (direction == SortDirection.DESCENDING) {
            SortDirection.ASCENDING
        } else {
            SortDirection.DESCENDING
        }
    )
}

@Immutable
data class TrackStat(
    val track: Track,
    val playCount: Int,
    val totalListenMs: Long,
    val lastPlayedAtMs: Long
)

@Immutable
data class ArtistStat(
    val artist: String,
    val playCount: Int,
    val totalListenMs: Long,
    val coverArtUri: String? = null,
    val seedColorArgb: Int? = null
)

@Immutable
data class GenreStat(
    val genre: String,
    val playCount: Int,
    val totalListenMs: Long,
    val sharePercent: Float
)

@Immutable
data class DayOfWeekStat(
    val dayOfWeek: Int,
    val shortLabel: String,
    val fullLabel: String,
    val totalListenMs: Long,
    val sessionCount: Int
)

@Immutable
data class HourOfDayStat(
    val hour: Int,
    val totalListenMs: Long
)

@Immutable
data class ListeningStatsState(
    val totalListenMs: Long = 0L,
    val todayListenMs: Long = 0L,
    val dailyAverageMs: Long = 0L,
    val longestStreakDays: Int = 0,
    val currentStreakDays: Int = 0,
    val longestSittingMs: Long = 0L,
    val longestSittingTrackCount: Int = 0,
    val longestSittingDateMs: Long = 0L,
    val peakDayLabel: String = "—",
    val peakDayListenMs: Long = 0L,
    val peakHour: Int = -1,
    val peakTimeWindowLabel: String = "—",
    val topSongs: List<TrackStat> = emptyList(),
    val topGenres: List<GenreStat> = emptyList(),
    val favoriteArtists: List<ArtistStat> = emptyList(),
    val newFavoriteSongs: List<TrackStat> = emptyList(),
    val dayOfWeekBreakdown: List<DayOfWeekStat> = emptyList(),
    val hourOfDayBreakdown: List<HourOfDayStat> = emptyList(),
    val totalPlays: Int = 0,
    val isDemoStats: Boolean = false
)

@Immutable
data class TurntableSettings(
    val themeSource: ThemeSource = ThemeSource.CATPPUCCIN_MOCHA,
    val darkMode: DarkModePreference = DarkModePreference.SYSTEM,
    val vinylMaterial: VinylMaterial = VinylMaterial.CLASSIC_BLACK,
    val plinthStyle: PlinthStyle = PlinthStyle.DYNAMIC_SURFACE,
    val pixelStyle: PixelStyle = PixelStyle.HI_BIT_64,
    val autoFetchMissingArtwork: Boolean = true,
    val autoFetchMissingLyrics: Boolean = true,
    val vinylCrackleEnabled: Boolean = false,
    val vinylCrackleLevel: Float = 0.25f,
    val gaplessEnabled: Boolean = true,
    val crossfadeSeconds: Int = 0,
    val hapticsEnabled: Boolean = true,
    val reducedMotion: Boolean = false,
    val showStrobeDots: Boolean = true,
    val showAudioBadges: Boolean = true,
    val sortOption: SortOption = SortOption()
)

@Immutable
data class EqBand(
    val index: Int,
    val centerFreqHz: Int,
    val label: String,
    val levelDb: Float
)

enum class EqPreset(val displayName: String, val gainsDb: List<Float>) {
    FLAT("Flat", listOf(0f, 0f, 0f, 0f, 0f)),
    VINYL_WARMTH("Vinyl Warmth", listOf(3.0f, 2.0f, 0.0f, -1.0f, -1.5f)),
    AUDIOPHILE("Audiophile", listOf(1.0f, 0.0f, 0.5f, 1.5f, 2.0f)),
    DEEP_BASS("Deep Bass", listOf(5.0f, 3.0f, 0.0f, 0.0f, 0.5f)),
    VOCAL_PRESENCE("Vocal Presence", listOf(-1.5f, 0.0f, 3.5f, 2.5f, 0.5f)),
    LATE_NIGHT("Late Night", listOf(2.5f, 1.0f, -0.5f, 0.5f, -2.0f)),
    CUSTOM("Custom", listOf(0f, 0f, 0f, 0f, 0f))
}

fun defaultEqBands(preset: EqPreset = EqPreset.VINYL_WARMTH): List<EqBand> {
    val specs = listOf(
        60 to "60 Hz",
        230 to "230 Hz",
        910 to "910 Hz",
        3600 to "3.6 kHz",
        14000 to "14 kHz"
    )
    return specs.mapIndexed { index, (freq, label) ->
        EqBand(
            index = index,
            centerFreqHz = freq,
            label = label,
            levelDb = preset.gainsDb.getOrElse(index) { 0f }
        )
    }
}

@Immutable
data class EqState(
    val enabled: Boolean = false,
    val preset: EqPreset = EqPreset.VINYL_WARMTH,
    val bands: List<EqBand> = defaultEqBands(EqPreset.VINYL_WARMTH),
    val bassBoostStrength: Float = 0f
)

@Immutable
data class PlaybackState(
    val currentTrack: Track? = null,
    val queue: List<Track> = emptyList(),
    val currentIndex: Int = -1,
    val isPlaying: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val rpmSpeed: RpmSpeed = RpmSpeed.RPM_33,
    val pitchPercent: Float = 0f,
    val shuffleEnabled: Boolean = false,
    val repeatMode: RepeatMode = RepeatMode.OFF,
    val sleepTimerRemainingMs: Long? = null,
    val lyrics: List<LyricLine> = emptyList(),
    val lyricsSource: String = "",
    val isFetchingLyrics: Boolean = false,
    val activeArtworkSeedColorArgb: Int? = null
) {
    val progress: Float
        get() = if (durationMs > 0L) (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) else 0f

    val effectivePlaybackSpeed: Float
        get() {
            val baseRatio = if (rpmSpeed == RpmSpeed.RPM_45) 45.0f / 33.333f else 1.0f
            return (baseRatio * (1f + pitchPercent / 100f)).coerceIn(0.5f, 2.0f)
        }
}

@Immutable
data class LibraryState(
    val tracks: List<Track> = emptyList(),
    val albums: List<AlbumCrate> = emptyList(),
    val artists: List<ArtistCrate> = emptyList(),
    val folders: List<FolderCrate> = emptyList(),
    val userCrates: List<UserCrate> = emptyList(),
    val recentTracks: List<Track> = emptyList(),
    val favoriteTrackIds: Set<Long> = emptySet(),
    val isScanning: Boolean = false,
    val hasAudioPermission: Boolean = false,
    val isUsingDemoCrates: Boolean = false,
    val searchQuery: String = "",
    val sortOption: SortOption = SortOption()
)

object PlatterMeta {
    const val APP_NAME = "Platter"
    const val VERSION_NAME = "1.1.0"
    const val TAGLINE = "High-Bit Pixel Local Vinyl Player"
    const val CREATOR_NAME = "Solus D. Monkey"
    const val GITHUB_USERNAME = "Solus-001"
    const val GITHUB_PROFILE_URL = "https://github.com/Solus-001"
    const val GITHUB_REPO_SLUG = "Solus-001/platter"
    const val GITHUB_REPO_URL = "https://github.com/Solus-001/platter"
}
