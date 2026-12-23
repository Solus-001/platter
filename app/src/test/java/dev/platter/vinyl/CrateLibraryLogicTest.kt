package dev.platter.vinyl

import dev.platter.vinyl.model.AlbumCrate
import dev.platter.vinyl.model.DemoCrateData
import dev.platter.vinyl.model.PlaybackState
import dev.platter.vinyl.model.RpmSpeed
import dev.platter.vinyl.model.Track
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class CrateLibraryLogicTest {

    private fun sampleTrack(
        id: Long,
        title: String = "Track $id",
        artist: String = "Artist",
        album: String = "Album",
        durationMs: Long = 180_000L,
        discNumber: Int = 1,
        trackNumber: Int = id.toInt(),
        mimeType: String = "audio/flac",
        filePath: String = "/music/$title.flac",
        sampleRateHz: Int = 96000,
        bitDepth: Int = 24,
        bitrateKbps: Int = 2100,
        albumArtUri: String? = null,
        resolvedArtPath: String? = null,
        remoteArtUrl: String? = null
    ) = Track(
        id = id,
        title = title,
        artist = artist,
        album = album,
        albumId = 1L,
        durationMs = durationMs,
        trackNumber = trackNumber,
        discNumber = discNumber,
        contentUri = "content://media/external/audio/media/$id",
        albumArtUri = albumArtUri,
        resolvedArtPath = resolvedArtPath,
        remoteArtUrl = remoteArtUrl,
        filePath = filePath,
        mimeType = mimeType,
        bitrateKbps = bitrateKbps,
        sampleRateHz = sampleRateHz,
        bitDepth = bitDepth
    )

    @Test
    fun albumCrate_sideSplit_emptyAndSingleTrack() {
        val empty = AlbumCrate(albumId = 1L, title = "Empty", artist = "A")
        assertTrue(empty.sideATracks.isEmpty())
        assertTrue(empty.sideBTracks.isEmpty())
        assertEquals(0L, empty.totalDurationMs)

        val single = AlbumCrate(
            albumId = 2L,
            title = "Single",
            artist = "A",
            tracks = listOf(sampleTrack(1L, durationMs = 210_000L))
        )
        assertEquals(listOf(1L), single.sideATracks.map { it.id })
        assertTrue(single.sideBTracks.isEmpty())
        assertEquals(210_000L, single.totalDurationMs)
    }

    @Test
    fun albumCrate_sideSplit_evenAndOddCounts() {
        val even = AlbumCrate(
            albumId = 1L,
            title = "Even LP",
            artist = "A",
            tracks = (1L..6L).map { sampleTrack(it) }
        )
        assertEquals(listOf(1L, 2L, 3L), even.sideATracks.map { it.id })
        assertEquals(listOf(4L, 5L, 6L), even.sideBTracks.map { it.id })

        val odd = AlbumCrate(
            albumId = 2L,
            title = "Odd LP",
            artist = "A",
            tracks = (1L..5L).map { sampleTrack(it) }
        )
        assertEquals(listOf(1L, 2L, 3L), odd.sideATracks.map { it.id })
        assertEquals(listOf(4L, 5L), odd.sideBTracks.map { it.id })
    }

    @Test
    fun albumCrate_sideSplit_respectsMultiDisc() {
        val doubleLp = AlbumCrate(
            albumId = 10L,
            title = "Double LP",
            artist = "A",
            tracks = listOf(
                sampleTrack(1L, discNumber = 1),
                sampleTrack(2L, discNumber = 1),
                sampleTrack(3L, discNumber = 1),
                sampleTrack(4L, discNumber = 2)
            )
        )
        assertEquals(listOf(1L, 2L, 3L), doubleLp.sideATracks.map { it.id })
        assertEquals(listOf(4L), doubleLp.sideBTracks.map { it.id })
    }

    @Test
    fun albumCrate_totalDurationMs_clampsNegativeDurations() {
        val album = AlbumCrate(
            albumId = 1L,
            title = "Mix",
            artist = "A",
            tracks = listOf(
                sampleTrack(1L, durationMs = 120_000L),
                sampleTrack(2L, durationMs = -5_000L),
                sampleTrack(3L, durationMs = 80_000L)
            )
        )
        assertEquals(200_000L, album.totalDurationMs)
    }

    @Test
    fun displayArtUri_prefersResolvedLocalThenMediaStoreThenRemote() {
        val allThree = sampleTrack(
            1L,
            resolvedArtPath = "/data/user/0/dev.platter.vinyl/files/artwork_cache/a.jpg",
            albumArtUri = "content://media/external/audio/albumart/9",
            remoteArtUrl = "https://is1-ssl.mzstatic.com/image/thumb/a.jpg"
        )
        assertEquals(
            "file:///data/user/0/dev.platter.vinyl/files/artwork_cache/a.jpg",
            allThree.displayArtUri
        )

        val resolvedUri = sampleTrack(
            2L,
            resolvedArtPath = "file:///tmp/cover.png",
            albumArtUri = "content://media/external/audio/albumart/9"
        )
        assertEquals("file:///tmp/cover.png", resolvedUri.displayArtUri)

        val localOnly = sampleTrack(
            3L,
            albumArtUri = "content://media/external/audio/albumart/9",
            remoteArtUrl = "https://is1-ssl.mzstatic.com/image/thumb/a.jpg"
        )
        assertEquals("content://media/external/audio/albumart/9", localOnly.displayArtUri)

        val remoteOnly = sampleTrack(
            4L,
            resolvedArtPath = "   ",
            albumArtUri = "",
            remoteArtUrl = "https://is1-ssl.mzstatic.com/image/thumb/a.jpg"
        )
        assertEquals("https://is1-ssl.mzstatic.com/image/thumb/a.jpg", remoteOnly.displayArtUri)

        assertNull(sampleTrack(5L).displayArtUri)

        val album = AlbumCrate(
            albumId = 1L,
            title = "Album",
            artist = "Artist",
            resolvedArtPath = "/cache/cover.png",
            albumArtUri = "content://media/external/audio/albumart/1",
            remoteArtUrl = "https://example.com/c.jpg"
        )
        assertEquals("file:///cache/cover.png", album.displayArtUri)
    }

    @Test
    fun track_codecAndLosslessBadges() {
        val flac = sampleTrack(1L, mimeType = "audio/flac", sampleRateHz = 96000, bitDepth = 24)
        assertTrue(flac.isLossless)
        assertEquals("FLAC", flac.codecLabel)
        assertEquals("FLAC · 24-bit/96 kHz", flac.audioQualityLabel)

        val flac44 = sampleTrack(2L, mimeType = "audio/flac", sampleRateHz = 44100, bitDepth = 16)
        assertTrue(flac44.isLossless)
        assertEquals("FLAC · 16-bit/44.1 kHz", flac44.audioQualityLabel)

        val mp3 = sampleTrack(
            3L,
            mimeType = "audio/mpeg",
            filePath = "/music/song.mp3",
            sampleRateHz = 44100,
            bitDepth = 16,
            bitrateKbps = 320
        )
        assertFalse(mp3.isLossless)
        assertEquals("MP3", mp3.codecLabel)
        assertEquals("MP3 · 320 kbps", mp3.audioQualityLabel)

        val aac = sampleTrack(4L, mimeType = "audio/mp4", filePath = "/music/song.m4a", bitrateKbps = 0)
        assertFalse(aac.isLossless)
        assertEquals("AAC", aac.codecLabel)
        assertEquals("AAC", aac.audioQualityLabel)
    }

    @Test
    fun playbackState_progressAndSpeedCalculations() {
        val zero = PlaybackState(positionMs = 5_000L, durationMs = 0L)
        assertEquals(0f, zero.progress, 0.0001f)

        val mid = PlaybackState(positionMs = 60_000L, durationMs = 120_000L)
        assertEquals(0.5f, mid.progress, 0.0001f)

        val over = PlaybackState(positionMs = 150_000L, durationMs = 120_000L)
        assertEquals(1f, over.progress, 0.0001f)

        val rpm33 = PlaybackState(rpmSpeed = RpmSpeed.RPM_33, pitchPercent = 0f)
        assertEquals(1.0f, rpm33.effectivePlaybackSpeed, 0.001f)

        val rpm45 = PlaybackState(rpmSpeed = RpmSpeed.RPM_45, pitchPercent = 0f)
        assertEquals(45f / 33.333f, rpm45.effectivePlaybackSpeed, 0.001f)

        val pitched = PlaybackState(rpmSpeed = RpmSpeed.RPM_33, pitchPercent = -8f)
        assertEquals(0.92f, pitched.effectivePlaybackSpeed, 0.001f)
    }

    @Test
    fun demoCrateData_isConsistentAndRich() {
        assertTrue(DemoCrateData.albums.size >= 4)
        assertTrue(DemoCrateData.tracks.size >= 15)
        assertTrue(DemoCrateData.artists.isNotEmpty())
        assertTrue(DemoCrateData.folders.isNotEmpty())
        assertTrue(DemoCrateData.userCrates.isNotEmpty())

        DemoCrateData.albums.forEach { album ->
            assertTrue(album.tracks.isNotEmpty())
            assertTrue(album.sideATracks.isNotEmpty())
            assertTrue(album.totalDurationMs > 0L)
        }

        val trackIds = DemoCrateData.tracks.map { it.id }.toSet()
        DemoCrateData.userCrates.forEach { crate ->
            assertTrue(crate.trackIds.all { it in trackIds })
        }

        val lyrics = DemoCrateData.lyricsForTrack(-1001L)
        assertTrue(lyrics.size >= 5)
        assertEquals(lyrics.sortedBy { it.timestampMs }, lyrics)
    }

    @Test
    fun searchFiltering_matchesTitleArtistAlbumAndFolder() {
        val albums = DemoCrateData.albums
        val tracks = DemoCrateData.tracks
        val query = "halvorsen"

        val matchedTracks = tracks.filter {
            it.title.contains(query, ignoreCase = true) ||
                it.artist.contains(query, ignoreCase = true) ||
                it.album.contains(query, ignoreCase = true) ||
                it.folderName.contains(query, ignoreCase = true)
        }
        val matchedAlbums = albums.filter {
            it.title.contains(query, ignoreCase = true) ||
                it.artist.contains(query, ignoreCase = true)
        }

        assertEquals(5, matchedTracks.size)
        assertEquals(listOf("Midnight Pressing"), matchedAlbums.map { it.title })
    }

    @Test
    fun manifestAndSdk_satisfyLocalPlaybackAndArtworkOnlyNetworkContract() {
        val projectRoot = generateSequence(File(System.getProperty("user.dir") ?: ".")) { it.parentFile }
            .firstOrNull { File(it, "app/src/main/AndroidManifest.xml").exists() }
            ?: File("/home/solus/.gemini/antigravity/scratch/platter")

        val manifestFile = File(projectRoot, "app/src/main/AndroidManifest.xml")
        assertTrue("AndroidManifest.xml must exist at ${manifestFile.absolutePath}", manifestFile.exists())
        val manifest = manifestFile.readText()

        // Must support local media permissions for API 30-36
        assertTrue(manifest.contains("android.permission.READ_EXTERNAL_STORAGE"))
        assertTrue(manifest.contains("android.permission.READ_MEDIA_AUDIO"))
        assertTrue(manifest.contains("android.permission.FOREGROUND_SERVICE_MEDIA_PLAYBACK"))
        assertTrue(
            manifest.contains("dev.platter.vinyl.player.PlatterPlaybackService") ||
                manifest.contains("android:name=\".player.PlatterPlaybackService\"")
        )

        // INTERNET / ACCESS_NETWORK_STATE are strictly permitted for missing cover-art fetch only
        assertFalse(manifest.contains("android.permission.ACCESS_FINE_LOCATION"))
        assertFalse(manifest.contains("android.permission.RECORD_AUDIO"))
        assertFalse(manifest.contains("android.permission.CAMERA"))
        assertFalse(manifest.contains("com.android.vending.BILLING"))

        // Verify Gradle minSdk = 30, targetSdk = 36
        val appGradle = File(projectRoot, "app/build.gradle.kts")
        assertTrue("app/build.gradle.kts must exist", appGradle.exists())
        val gradleText = appGradle.readText()
        assertTrue("minSdk must be 30", Regex("""minSdk\s*=\s*30""").containsMatchIn(gradleText))
        assertTrue("targetSdk must be 36", Regex("""targetSdk\s*=\s*36""").containsMatchIn(gradleText))

        // Ensure playback code never contains remote audio streaming URLs
        val playerDir = File(projectRoot, "app/src/main/java/dev/platter/vinyl/player")
        if (playerDir.exists()) {
            playerDir.walkTopDown().filter { it.isFile && it.extension == "kt" }.forEach { file ->
                val text = file.readText()
                assertFalse(
                    "Player file ${file.name} must not contain remote HTTP audio URLs",
                    Regex("""https?://""").containsMatchIn(text)
                )
            }
        }
    }
}
