package dev.platter.vinyl.model

object DemoCrateData {

    val albums: List<AlbumCrate> by lazy {
        listOf(
            amberHorizonsAlbum,
            midnightPressingAlbum,
            botanicalTapesAlbum,
            coastalWaxAlbum,
            ceramicEchoesAlbum,
            velvetMonorailAlbum
        )
    }

    val tracks: List<Track> by lazy {
        albums.flatMap { it.tracks }
    }

    val artists: List<ArtistCrate> by lazy {
        tracks.groupBy { it.artist }.map { (artistName, artistTracks) ->
            val albumIds = artistTracks.map { it.albumId }.distinct()
            ArtistCrate(
                name = artistName,
                albumCount = albumIds.size,
                trackCount = artistTracks.size,
                coverArtUri = artistTracks.firstOrNull()?.albumArtUri,
                tracks = artistTracks
            )
        }.sortedBy { it.name }
    }

    val folders: List<FolderCrate> by lazy {
        tracks.groupBy { it.folderName }.map { (folder, folderTracks) ->
            FolderCrate(
                path = "/storage/emulated/0/Music/Vinyl/$folder",
                displayName = folder,
                trackCount = folderTracks.size,
                coverArtUri = folderTracks.firstOrNull()?.albumArtUri,
                tracks = folderTracks
            )
        }.sortedBy { it.displayName }
    }

    val userCrates: List<UserCrate> by lazy {
        listOf(
            UserCrate(
                id = -101L,
                name = "Late Night Side B",
                description = "Warm keys, tape hiss, and unhurried grooves after midnight.",
                trackIds = listOf(-1004L, -2002L, -2005L, -4003L, -5004L),
                createdAtMs = 1731628800000L
            ),
            UserCrate(
                id = -102L,
                name = "Sunday Morning Coffee",
                description = "Sunlight through blinds and crisp acoustic pressings.",
                trackIds = listOf(-1001L, -3001L, -3003L, -4001L, -6001L),
                createdAtMs = 1731715200000L
            ),
            UserCrate(
                id = -103L,
                name = "Hi-Res Showcases",
                description = "24-bit analog transfers tuned to test the needle.",
                trackIds = listOf(-1002L, -2001L, -3002L, -5001L, -6002L),
                createdAtMs = 1731801600000L
            )
        )
    }

    val favoriteIds: Set<Long> = setOf(-1001L, -2001L, -3002L, -5001L, -6002L)

    fun lyricsForTrack(trackId: Long): List<LyricLine> = when (trackId) {
        -1001L -> listOf(
            LyricLine(0L, "Needle drops into the quiet dust"),
            LyricLine(18000L, "Amber light spills on the cedar floor"),
            LyricLine(37000L, "Half past five and every lamp turns low"),
            LyricLine(56000L, "Spin the dusk until the shadows slow"),
            LyricLine(76000L, "Brass and vinyl breathing in the room"),
            LyricLine(98000L, "Every scratch remembers where we've been"),
            LyricLine(122000L, "Let the warm groove carry us ashore"),
            LyricLine(148000L, "Turn the sleeve and listen one time more"),
            LyricLine(174000L, "Gold dust settling along the rim"),
            LyricLine(201000L, "Even silence hums a minor fifth")
        )
        -2001L -> listOf(
            LyricLine(0L, "Rain along the avenue in cobalt blue"),
            LyricLine(21000L, "Subway glass reflecting sodium glow"),
            LyricLine(43000L, "Midnight pressing fresh off the lathe"),
            LyricLine(65000L, "Counterweight balanced on a quiet breath"),
            LyricLine(89000L, "No notifications past the garden gate"),
            LyricLine(112000L, "Only upright bass and velvet snare"),
            LyricLine(138000L, "Thirty-three and one third turns of time"),
            LyricLine(164000L, "Keeping both our evenings out of haste")
        )
        -3002L -> listOf(
            LyricLine(0L, "Greenhouse windows misted with the spring"),
            LyricLine(19000L, "Fern shadows dancing on the cream label"),
            LyricLine(40000L, "Tape loop circling like morning birds"),
            LyricLine(62000L, "Cedar chords unfolding leaf by leaf"),
            LyricLine(85000L, "Hold the moment lightly in your palm"),
            LyricLine(110000L, "Let the analog horizon stay")
        )
        else -> listOf(
            LyricLine(0L, "Instrumental pressing · Side A groove"),
            LyricLine(26000L, "Recorded direct to two-inch analog tape"),
            LyricLine(58000L, "Warm midrange, wide stereo stage"),
            LyricLine(94000L, "Mastered at half-speed for deep dynamics"),
            LyricLine(132000L, "Drop the cue lever and settle in"),
            LyricLine(170000L, "Fade softly into the run-out lock groove")
        )
    }

    fun initialPlaybackState(): PlaybackState {
        val initialAlbum = amberHorizonsAlbum
        val initialTrack = initialAlbum.tracks.first()
        return PlaybackState(
            currentTrack = initialTrack,
            queue = initialAlbum.tracks,
            currentIndex = 0,
            isPlaying = false,
            positionMs = 42_000L,
            durationMs = initialTrack.durationMs,
            rpmSpeed = RpmSpeed.RPM_33,
            pitchPercent = 0f,
            shuffleEnabled = false,
            repeatMode = RepeatMode.OFF,
            lyrics = lyricsForTrack(initialTrack.id),
            lyricsSource = "Demo",
            activeArtworkSeedColorArgb = initialAlbum.vibrantColorArgb
        )
    }

    fun initialLibraryState(hasAudioPermission: Boolean = false): LibraryState = LibraryState(
        tracks = tracks,
        albums = albums,
        artists = artists,
        folders = folders,
        userCrates = userCrates,
        recentTracks = listOf(tracks[0], tracks[6], tracks[12], tracks[17], tracks[21], tracks[26]),
        favoriteTrackIds = favoriteIds,
        isScanning = false,
        hasAudioPermission = hasAudioPermission,
        isUsingDemoCrates = true,
        searchQuery = ""
    )

    private fun demoTrack(
        id: Long,
        title: String,
        artist: String,
        album: String,
        albumId: Long,
        durationMs: Long,
        trackNumber: Int,
        year: Int,
        folderName: String,
        mimeType: String = "audio/flac",
        sampleRateHz: Int = 96000,
        bitDepth: Int = 24,
        bitrateKbps: Int = 2100,
        discNumber: Int = 1,
        genre: String = "Jazz Fusion",
        playCount: Int = 0
    ): Track = Track(
        id = id,
        title = title,
        artist = artist,
        album = album,
        albumId = albumId,
        durationMs = durationMs,
        trackNumber = trackNumber,
        discNumber = discNumber,
        year = year,
        contentUri = "demo://track/$id",
        albumArtUri = null,
        filePath = "/storage/emulated/0/Music/Vinyl/$folderName/${trackNumber.toString().padStart(2, '0')} - $title.flac",
        folderName = folderName,
        mimeType = mimeType,
        bitrateKbps = bitrateKbps,
        sampleRateHz = sampleRateHz,
        bitDepth = bitDepth,
        fileSizeBytes = (durationMs / 1000L) * (bitrateKbps * 125L),
        dateAddedSec = 1732000000L + id,
        genre = genre,
        playCount = playCount,
        isFavorite = id in favoriteIds,
        isDemo = true
    )

    private val amberHorizonsAlbum = AlbumCrate(
        albumId = -10L,
        title = "Amber Horizons",
        artist = "Harbor & Reed",
        year = 2024,
        dominantColorArgb = 0xFF7D3B12.toInt(),
        vibrantColorArgb = 0xFFD97228.toInt(),
        tracks = listOf(
            demoTrack(-1001L, "Sunlit Needle", "Harbor & Reed", "Amber Horizons", -10L, 234_000L, 1, 2024, "Harbor & Reed - Amber Horizons", genre = "Nu-Jazz", playCount = 34),
            demoTrack(-1002L, "Cedar & Brass", "Harbor & Reed", "Amber Horizons", -10L, 278_000L, 2, 2024, "Harbor & Reed - Amber Horizons", genre = "Nu-Jazz", playCount = 21),
            demoTrack(-1003L, "Warm Signal", "Harbor & Reed", "Amber Horizons", -10L, 198_000L, 3, 2024, "Harbor & Reed - Amber Horizons", genre = "Nu-Jazz", playCount = 14),
            demoTrack(-1004L, "Glass Veranda", "Harbor & Reed", "Amber Horizons", -10L, 261_000L, 4, 2024, "Harbor & Reed - Amber Horizons", genre = "Nu-Jazz", playCount = 18),
            demoTrack(-1005L, "Dusk on 45", "Harbor & Reed", "Amber Horizons", -10L, 212_000L, 5, 2024, "Harbor & Reed - Amber Horizons", genre = "Nu-Jazz", playCount = 9),
            demoTrack(-1006L, "Run-Out Reverie", "Harbor & Reed", "Amber Horizons", -10L, 294_000L, 6, 2024, "Harbor & Reed - Amber Horizons", genre = "Nu-Jazz", playCount = 12)
        )
    )

    private val midnightPressingAlbum = AlbumCrate(
        albumId = -20L,
        title = "Midnight Pressing",
        artist = "Nora Halvorsen Quartet",
        year = 2023,
        dominantColorArgb = 0xFF17274D.toInt(),
        vibrantColorArgb = 0xFF4A78D0.toInt(),
        tracks = listOf(
            demoTrack(-2001L, "Cobalt Avenue", "Nora Halvorsen Quartet", "Midnight Pressing", -20L, 286_000L, 1, 2023, "Nora Halvorsen - Midnight Pressing", sampleRateHz = 88200, genre = "Modern Jazz", playCount = 29),
            demoTrack(-2002L, "Velvet Snare", "Nora Halvorsen Quartet", "Midnight Pressing", -20L, 249_000L, 2, 2023, "Nora Halvorsen - Midnight Pressing", sampleRateHz = 88200, genre = "Modern Jazz", playCount = 19),
            demoTrack(-2003L, "Counterweight Waltz", "Nora Halvorsen Quartet", "Midnight Pressing", -20L, 315_000L, 3, 2023, "Nora Halvorsen - Midnight Pressing", sampleRateHz = 88200, genre = "Modern Jazz", playCount = 11),
            demoTrack(-2004L, "Sodium Glow", "Nora Halvorsen Quartet", "Midnight Pressing", -20L, 224_000L, 4, 2023, "Nora Halvorsen - Midnight Pressing", sampleRateHz = 88200, genre = "Modern Jazz", playCount = 8),
            demoTrack(-2005L, "Last Train to Bergen", "Nora Halvorsen Quartet", "Midnight Pressing", -20L, 338_000L, 5, 2023, "Nora Halvorsen - Midnight Pressing", sampleRateHz = 88200, genre = "Modern Jazz", playCount = 16)
        )
    )

    private val botanicalTapesAlbum = AlbumCrate(
        albumId = -30L,
        title = "Botanical Tapes",
        artist = "Koji Takahashi",
        year = 2025,
        dominantColorArgb = 0xFF1F4231.toInt(),
        vibrantColorArgb = 0xFF4F9A6E.toInt(),
        tracks = listOf(
            demoTrack(-3001L, "Greenhouse Morning", "Koji Takahashi", "Botanical Tapes", -30L, 205_000L, 1, 2025, "Koji Takahashi - Botanical Tapes", sampleRateHz = 48000, bitDepth = 24, bitrateKbps = 1580, genre = "Ambient", playCount = 17),
            demoTrack(-3002L, "Moss & Reel", "Koji Takahashi", "Botanical Tapes", -30L, 256_000L, 2, 2025, "Koji Takahashi - Botanical Tapes", sampleRateHz = 48000, bitDepth = 24, bitrateKbps = 1580, genre = "Ambient", playCount = 26),
            demoTrack(-3003L, "Rain on Cedar", "Koji Takahashi", "Botanical Tapes", -30L, 189_000L, 3, 2025, "Koji Takahashi - Botanical Tapes", sampleRateHz = 48000, bitDepth = 24, bitrateKbps = 1580, genre = "Ambient", playCount = 13),
            demoTrack(-3004L, "Ceramic Teacup", "Koji Takahashi", "Botanical Tapes", -30L, 241_000L, 4, 2025, "Koji Takahashi - Botanical Tapes", sampleRateHz = 48000, bitDepth = 24, bitrateKbps = 1580, genre = "Ambient", playCount = 10),
            demoTrack(-3005L, "Fern Courtyard", "Koji Takahashi", "Botanical Tapes", -30L, 272_000L, 5, 2025, "Koji Takahashi - Botanical Tapes", sampleRateHz = 48000, bitDepth = 24, bitrateKbps = 1580, genre = "Ambient", playCount = 7),
            demoTrack(-3006L, "Night Garden Loop", "Koji Takahashi", "Botanical Tapes", -30L, 304_000L, 6, 2025, "Koji Takahashi - Botanical Tapes", sampleRateHz = 48000, bitDepth = 24, bitrateKbps = 1580, genre = "Ambient", playCount = 15)
        )
    )

    private val coastalWaxAlbum = AlbumCrate(
        albumId = -40L,
        title = "Saltwater Mono",
        artist = "The Tidehouse Trio",
        year = 2022,
        dominantColorArgb = 0xFF144A52.toInt(),
        vibrantColorArgb = 0xFF2EA7B8.toInt(),
        tracks = listOf(
            demoTrack(-4001L, "Harbor Fog", "The Tidehouse Trio", "Saltwater Mono", -40L, 222_000L, 1, 2022, "Tidehouse Trio - Saltwater Mono", sampleRateHz = 44100, bitDepth = 16, bitrateKbps = 920, genre = "Downtempo", playCount = 12),
            demoTrack(-4002L, "Driftwood Dub", "The Tidehouse Trio", "Saltwater Mono", -40L, 267_000L, 2, 2022, "Tidehouse Trio - Saltwater Mono", sampleRateHz = 44100, bitDepth = 16, bitrateKbps = 920, genre = "Downtempo", playCount = 9),
            demoTrack(-4003L, "Lighthouse Static", "The Tidehouse Trio", "Saltwater Mono", -40L, 295_000L, 3, 2022, "Tidehouse Trio - Saltwater Mono", sampleRateHz = 44100, bitDepth = 16, bitrateKbps = 920, genre = "Downtempo", playCount = 14),
            demoTrack(-4004L, "Low Tide Keys", "The Tidehouse Trio", "Saltwater Mono", -40L, 214_000L, 4, 2022, "Tidehouse Trio - Saltwater Mono", sampleRateHz = 44100, bitDepth = 16, bitrateKbps = 920, genre = "Downtempo", playCount = 6)
        )
    )

    private val ceramicEchoesAlbum = AlbumCrate(
        albumId = -50L,
        title = "Ceramic Echoes",
        artist = "Maren Solis",
        year = 2024,
        dominantColorArgb = 0xFF5D1E37.toInt(),
        vibrantColorArgb = 0xFFD0527F.toInt(),
        tracks = listOf(
            demoTrack(-5001L, "Kiln & Ribbon", "Maren Solis", "Ceramic Echoes", -50L, 243_000L, 1, 2024, "Maren Solis - Ceramic Echoes", sampleRateHz = 96000, genre = "Neo-Soul", playCount = 24),
            demoTrack(-5002L, "Rosewood Delay", "Maren Solis", "Ceramic Echoes", -50L, 219_000L, 2, 2024, "Maren Solis - Ceramic Echoes", sampleRateHz = 96000, genre = "Neo-Soul", playCount = 16),
            demoTrack(-5003L, "Satin Overdrive", "Maren Solis", "Ceramic Echoes", -50L, 252_000L, 3, 2024, "Maren Solis - Ceramic Echoes", sampleRateHz = 96000, genre = "Neo-Soul", playCount = 10),
            demoTrack(-5004L, "Porcelain Rain", "Maren Solis", "Ceramic Echoes", -50L, 287_000L, 4, 2024, "Maren Solis - Ceramic Echoes", sampleRateHz = 96000, genre = "Neo-Soul", playCount = 19),
            demoTrack(-5005L, "Plum Twilight", "Maren Solis", "Ceramic Echoes", -50L, 231_000L, 5, 2024, "Maren Solis - Ceramic Echoes", sampleRateHz = 96000, genre = "Neo-Soul", playCount = 8)
        )
    )

    private val velvetMonorailAlbum = AlbumCrate(
        albumId = -60L,
        title = "Velvet Monorail",
        artist = "Atelier North",
        year = 2021,
        dominantColorArgb = 0xFF3E2960.toInt(),
        vibrantColorArgb = 0xFF9366E0.toInt(),
        tracks = listOf(
            demoTrack(-6001L, "Platform Nine", "Atelier North", "Velvet Monorail", -60L, 201_000L, 1, 2021, "Atelier North - Velvet Monorail", mimeType = "audio/mpeg", sampleRateHz = 44100, bitDepth = 16, bitrateKbps = 320, genre = "City Pop", playCount = 15),
            demoTrack(-6002L, "Chrome Horizon", "Atelier North", "Velvet Monorail", -60L, 265_000L, 2, 2021, "Atelier North - Velvet Monorail", mimeType = "audio/mpeg", sampleRateHz = 44100, bitDepth = 16, bitrateKbps = 320, genre = "City Pop", playCount = 22),
            demoTrack(-6003L, "Subway Serenade", "Atelier North", "Velvet Monorail", -60L, 238_000L, 3, 2021, "Atelier North - Velvet Monorail", mimeType = "audio/mpeg", sampleRateHz = 44100, bitDepth = 16, bitrateKbps = 320, genre = "City Pop", playCount = 11),
            demoTrack(-6004L, "Lavender Static", "Atelier North", "Velvet Monorail", -60L, 274_000L, 4, 2021, "Atelier North - Velvet Monorail", mimeType = "audio/mpeg", sampleRateHz = 44100, bitDepth = 16, bitrateKbps = 320, genre = "City Pop", playCount = 7)
        )
    )

    val demoListeningStats: ListeningStatsState by lazy {
        val trackMap = tracks.associateBy { it.id }
        val nowMs = 1766500000000L
        val minuteMs = 60_000L
        val hourMs = 3_600_000L

        val topSongs = listOf(
            TrackStat(trackMap.getValue(-1001L), playCount = 34, totalListenMs = 132 * minuteMs, lastPlayedAtMs = nowMs - 25 * minuteMs),
            TrackStat(trackMap.getValue(-2001L), playCount = 29, totalListenMs = 128 * minuteMs, lastPlayedAtMs = nowMs - 2 * hourMs),
            TrackStat(trackMap.getValue(-3002L), playCount = 26, totalListenMs = 109 * minuteMs, lastPlayedAtMs = nowMs - 4 * hourMs),
            TrackStat(trackMap.getValue(-5001L), playCount = 24, totalListenMs = 96 * minuteMs, lastPlayedAtMs = nowMs - 6 * hourMs),
            TrackStat(trackMap.getValue(-6002L), playCount = 22, totalListenMs = 93 * minuteMs, lastPlayedAtMs = nowMs - 9 * hourMs),
            TrackStat(trackMap.getValue(-1002L), playCount = 21, totalListenMs = 91 * minuteMs, lastPlayedAtMs = nowMs - 14 * hourMs)
        )

        val newFavoriteSongs = listOf(
            TrackStat(trackMap.getValue(-3002L), playCount = 26, totalListenMs = 109 * minuteMs, lastPlayedAtMs = nowMs - 4 * hourMs),
            TrackStat(trackMap.getValue(-3001L), playCount = 17, totalListenMs = 58 * minuteMs, lastPlayedAtMs = nowMs - 1 * hourMs),
            TrackStat(trackMap.getValue(-5004L), playCount = 19, totalListenMs = 89 * minuteMs, lastPlayedAtMs = nowMs - 3 * hourMs),
            TrackStat(trackMap.getValue(-3006L), playCount = 15, totalListenMs = 74 * minuteMs, lastPlayedAtMs = nowMs - 5 * hourMs),
            TrackStat(trackMap.getValue(-1004L), playCount = 18, totalListenMs = 77 * minuteMs, lastPlayedAtMs = nowMs - 7 * hourMs)
        )

        val favoriteArtists = listOf(
            ArtistStat("Harbor & Reed", playCount = 108, totalListenMs = 434 * minuteMs, seedColorArgb = amberHorizonsAlbum.vibrantColorArgb),
            ArtistStat("Koji Takahashi", playCount = 88, totalListenMs = 352 * minuteMs, seedColorArgb = botanicalTapesAlbum.vibrantColorArgb),
            ArtistStat("Nora Halvorsen Quartet", playCount = 83, totalListenMs = 368 * minuteMs, seedColorArgb = midnightPressingAlbum.vibrantColorArgb),
            ArtistStat("Maren Solis", playCount = 77, totalListenMs = 312 * minuteMs, seedColorArgb = ceramicEchoesAlbum.vibrantColorArgb),
            ArtistStat("Atelier North", playCount = 55, totalListenMs = 219 * minuteMs, seedColorArgb = velvetMonorailAlbum.vibrantColorArgb)
        )

        val topGenres = listOf(
            GenreStat("Nu-Jazz", playCount = 108, totalListenMs = 434 * minuteMs, sharePercent = 23.4f),
            GenreStat("Modern Jazz", playCount = 83, totalListenMs = 368 * minuteMs, sharePercent = 19.9f),
            GenreStat("Ambient", playCount = 88, totalListenMs = 352 * minuteMs, sharePercent = 19.0f),
            GenreStat("Neo-Soul", playCount = 77, totalListenMs = 312 * minuteMs, sharePercent = 16.8f),
            GenreStat("City Pop", playCount = 55, totalListenMs = 219 * minuteMs, sharePercent = 11.8f),
            GenreStat("Downtempo", playCount = 41, totalListenMs = 168 * minuteMs, sharePercent = 9.1f)
        )

        val dayOfWeekBreakdown = listOf(
            DayOfWeekStat(1, "Mon", "Monday", 195 * minuteMs, 4),
            DayOfWeekStat(2, "Tue", "Tuesday", 220 * minuteMs, 5),
            DayOfWeekStat(3, "Wed", "Wednesday", 248 * minuteMs, 5),
            DayOfWeekStat(4, "Thu", "Thursday", 232 * minuteMs, 4),
            DayOfWeekStat(5, "Fri", "Friday", 318 * minuteMs, 6),
            DayOfWeekStat(6, "Sat", "Saturday", 386 * minuteMs, 7),
            DayOfWeekStat(7, "Sun", "Sunday", 254 * minuteMs, 5)
        )

        val hourMinutes = listOf(
            18, 8, 4, 2, 1, 3,
            14, 42, 68, 54, 49, 62,
            74, 58, 66, 82, 95, 118,
            142, 156, 178, 212, 234, 126
        )
        val hourOfDayBreakdown = hourMinutes.mapIndexed { hour, minutes ->
            HourOfDayStat(hour = hour, totalListenMs = minutes * minuteMs)
        }

        val totalListenMs = dayOfWeekBreakdown.sumOf { it.totalListenMs }
        ListeningStatsState(
            totalListenMs = totalListenMs,
            todayListenMs = 94 * minuteMs,
            dailyAverageMs = 132 * minuteMs,
            longestStreakDays = 19,
            currentStreakDays = 11,
            longestSittingMs = 168 * minuteMs,
            longestSittingTrackCount = 38,
            longestSittingDateMs = nowMs - 3 * 24 * hourMs,
            peakDayLabel = "Saturday",
            peakDayListenMs = 386 * minuteMs,
            peakHour = 22,
            peakTimeWindowLabel = "Late Night · 10 PM",
            topSongs = topSongs,
            topGenres = topGenres,
            favoriteArtists = favoriteArtists,
            newFavoriteSongs = newFavoriteSongs,
            dayOfWeekBreakdown = dayOfWeekBreakdown,
            hourOfDayBreakdown = hourOfDayBreakdown,
            totalPlays = 452,
            isDemoStats = true
        )
    }
}
