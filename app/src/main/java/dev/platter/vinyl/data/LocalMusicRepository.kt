package dev.platter.vinyl.data

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.util.Size
import androidx.core.content.ContextCompat
import androidx.palette.graphics.Palette
import dev.platter.vinyl.model.AlbumCrate
import dev.platter.vinyl.model.ArtistCrate
import dev.platter.vinyl.model.DemoCrateData
import dev.platter.vinyl.model.FolderCrate
import dev.platter.vinyl.model.Track
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

data class LibraryScanBundle(
    val tracks: List<Track>,
    val albums: List<AlbumCrate>,
    val artists: List<ArtistCrate>,
    val folders: List<FolderCrate>,
    val isDemo: Boolean
)

data class AlbumColors(
    val dominantColorArgb: Int?,
    val vibrantColorArgb: Int?
)

data class AudioTechInfo(
    val bitrateKbps: Int,
    val sampleRateHz: Int,
    val bitDepth: Int,
    val genre: String = ""
)

/**
 * Local MediaStore audio scanner, Palette artwork color extractor (memory + Room cached),
 * lazy audio metadata enricher, and playable Demo Vinyl Crate synthesizer.
 */
class LocalMusicRepository(
    private val context: Context,
    private val colorCacheDao: AlbumColorCacheDao,
    private val artworkFetcher: OnlineArtworkFetcher
) {
    private val appContext = context.applicationContext
    private val albumArtBaseUri: Uri = Uri.parse("content://media/external/audio/albumart")
    private val colorMemoryCache = ConcurrentHashMap<Long, AlbumColors>()
    private val techInfoCache = ConcurrentHashMap<Long, AudioTechInfo>()
    private val artworkReadableCache = ConcurrentHashMap<String, Boolean>()

    fun requiredAudioPermission(): String =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Manifest.permission.READ_MEDIA_AUDIO
        } else {
            Manifest.permission.READ_EXTERNAL_STORAGE
        }

    fun hasAudioPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            appContext,
            requiredAudioPermission()
        ) == PackageManager.PERMISSION_GRANTED
    }

    /**
     * Scans local device music via `MediaStore.Audio.Media.EXTERNAL_CONTENT_URI`
     * (`IS_MUSIC != 0`, `DURATION >= 5000ms`), applies any locally cached downloaded album art
     * and Palette colors, and builds sorted [AlbumCrate], [ArtistCrate], and [FolderCrate] lists.
     */
    suspend fun scanLocalLibrary(
        favoriteIds: Set<Long>,
        playCounts: Map<Long, Int> = emptyMap()
    ): LibraryScanBundle =
        withContext(Dispatchers.IO) {
            preloadColorCache()

            val tracks = mutableListOf<Track>()
            val projection = buildList {
                add(MediaStore.Audio.Media._ID)
                add(MediaStore.Audio.Media.TITLE)
                add(MediaStore.Audio.Media.ARTIST)
                add(MediaStore.Audio.Media.ALBUM)
                add(MediaStore.Audio.Media.ALBUM_ID)
                add(MediaStore.Audio.Media.DURATION)
                add(MediaStore.Audio.Media.TRACK)
                add(MediaStore.Audio.Media.YEAR)
                add(MediaStore.Audio.Media.DATA)
                add(MediaStore.Audio.Media.RELATIVE_PATH)
                add(MediaStore.Audio.Media.MIME_TYPE)
                add(MediaStore.Audio.Media.SIZE)
                add(MediaStore.Audio.Media.DATE_ADDED)
                add(MediaStore.Audio.Media.BITRATE)
                add(MediaStore.Audio.Media.DISC_NUMBER)
                add(MediaStore.Audio.Media.GENRE)
            }.toTypedArray()

            val selection = "${MediaStore.Audio.Media.IS_MUSIC} != 0 AND ${MediaStore.Audio.Media.DURATION} >= 5000"
            val sortOrder = "${MediaStore.Audio.Media.ALBUM} ASC, ${MediaStore.Audio.Media.TRACK} ASC"

            val cursor = try {
                appContext.contentResolver.query(
                    MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                    projection,
                    selection,
                    null,
                    sortOrder
                )
            } catch (_: SecurityException) {
                null
            }

            cursor?.use { c ->
                val idCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
                val titleCol = c.getColumnIndex(MediaStore.Audio.Media.TITLE)
                val artistCol = c.getColumnIndex(MediaStore.Audio.Media.ARTIST)
                val albumCol = c.getColumnIndex(MediaStore.Audio.Media.ALBUM)
                val albumIdCol = c.getColumnIndex(MediaStore.Audio.Media.ALBUM_ID)
                val durationCol = c.getColumnIndex(MediaStore.Audio.Media.DURATION)
                val trackCol = c.getColumnIndex(MediaStore.Audio.Media.TRACK)
                val yearCol = c.getColumnIndex(MediaStore.Audio.Media.YEAR)
                val dataCol = c.getColumnIndex(MediaStore.Audio.Media.DATA)
                val relPathCol = c.getColumnIndex(MediaStore.Audio.Media.RELATIVE_PATH)
                val mimeCol = c.getColumnIndex(MediaStore.Audio.Media.MIME_TYPE)
                val sizeCol = c.getColumnIndex(MediaStore.Audio.Media.SIZE)
                val dateCol = c.getColumnIndex(MediaStore.Audio.Media.DATE_ADDED)
                val bitrateCol = c.getColumnIndex(MediaStore.Audio.Media.BITRATE)
                val discCol = c.getColumnIndex(MediaStore.Audio.Media.DISC_NUMBER)
                val genreCol = c.getColumnIndex(MediaStore.Audio.Media.GENRE)

                val cachedArtByAlbumKey = HashMap<String, String?>()

                while (c.moveToNext()) {
                    val id = c.getLong(idCol)
                    val rawTitle = if (titleCol >= 0) c.getString(titleCol).orEmpty() else ""
                    val rawArtist = if (artistCol >= 0) c.getString(artistCol).orEmpty() else ""
                    val rawAlbum = if (albumCol >= 0) c.getString(albumCol).orEmpty() else ""
                    val albumId = if (albumIdCol >= 0) c.getLong(albumIdCol) else -1L
                    val durationMs = if (durationCol >= 0) c.getLong(durationCol) else 0L
                    val rawTrackNum = if (trackCol >= 0) c.getInt(trackCol) else 0
                    val explicitDisc = if (discCol >= 0 && !c.isNull(discCol)) {
                        c.getString(discCol)?.substringBefore("/")?.toIntOrNull() ?: 0
                    } else 0
                    val decodedDisc = when {
                        explicitDisc > 0 -> explicitDisc
                        rawTrackNum >= 1000 -> rawTrackNum / 1000
                        else -> 1
                    }
                    val decodedTrack = if (rawTrackNum >= 1000) rawTrackNum % 1000 else rawTrackNum
                    val year = if (yearCol >= 0) c.getInt(yearCol) else 0
                    val filePath = if (dataCol >= 0) c.getString(dataCol).orEmpty() else ""
                    val relPath = if (relPathCol >= 0) c.getString(relPathCol).orEmpty() else ""
                    val mimeType = (if (mimeCol >= 0) c.getString(mimeCol) else null)
                        ?.takeIf { it.isNotBlank() } ?: inferMimeFromPath(filePath)
                    val fileSize = if (sizeCol >= 0) c.getLong(sizeCol) else 0L
                    val dateAddedSec = if (dateCol >= 0) c.getLong(dateCol) else 0L
                    val rawBitrateBps = if (bitrateCol >= 0 && !c.isNull(bitrateCol)) c.getInt(bitrateCol) else 0
                    val cachedTech = techInfoCache[id]
                    val bitrateKbps = cachedTech?.bitrateKbps
                        ?: if (rawBitrateBps > 1000) rawBitrateBps / 1000 else estimateBitrateKbps(fileSize, durationMs)
                    val sampleRateHz = cachedTech?.sampleRateHz ?: 44100
                    val bitDepth = cachedTech?.bitDepth ?: inferDefaultBitDepth(mimeType, filePath, bitrateKbps)
                    val rawGenre = if (genreCol >= 0 && !c.isNull(genreCol)) {
                        c.getString(genreCol).orEmpty().trim()
                    } else ""
                    val genre = cachedTech?.genre?.takeIf { it.isNotBlank() }
                        ?: rawGenre.takeIf { it.isNotBlank() && !it.equals("<unknown>", ignoreCase = true) }
                        ?: ""

                    val artist = normalizeName(rawArtist, "Unknown Artist")
                    val album = normalizeName(rawAlbum, "Unknown Album")
                    val title = rawTitle.trim().ifBlank {
                        File(filePath).nameWithoutExtension.ifBlank { "Untitled Track" }
                    }
                    val contentUri = ContentUris.withAppendedId(
                        MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                        id
                    ).toString()
                    val albumArtUri = if (albumId > 0L) {
                        ContentUris.withAppendedId(albumArtBaseUri, albumId).toString()
                    } else null
                    val folderName = deriveFolderName(filePath, relPath)

                    val key = artworkFetcher.buildAlbumKey(artist, album)
                    val resolvedArtUri = cachedArtByAlbumKey.getOrPut(key) {
                        artworkFetcher.getCachedArtworkUri(artist, album)
                    }

                    tracks.add(
                        Track(
                            id = id,
                            title = title,
                            artist = artist,
                            album = album,
                            albumId = albumId,
                            durationMs = durationMs,
                            trackNumber = decodedTrack.coerceAtLeast(0),
                            discNumber = decodedDisc.coerceAtLeast(1),
                            year = year,
                            contentUri = contentUri,
                            albumArtUri = albumArtUri,
                            resolvedArtPath = resolvedArtUri?.removePrefix("file://"),
                            filePath = filePath,
                            folderName = folderName,
                            mimeType = mimeType,
                            bitrateKbps = bitrateKbps,
                            sampleRateHz = sampleRateHz,
                            bitDepth = bitDepth,
                            fileSizeBytes = fileSize,
                            dateAddedSec = dateAddedSec,
                            genre = genre,
                            playCount = playCounts[id] ?: 0,
                            isFavorite = id in favoriteIds,
                            isDemo = false
                        )
                    )
                }
            }

            buildLibrarySnapshot(
                tracks = tracks,
                colorLookup = colorMemoryCache,
                isDemo = false
            )
        }

    /**
     * Loads Demo Vinyl Crates backed by real locally synthesized warm Rhodes/vinyl-chord WAV files
     * inside `context.cacheDir/demo_vinyl/` so ExoPlayer plays actual music immediately.
     */
    suspend fun loadDemoCrates(favoriteIds: Set<Long>): LibraryScanBundle =
        withContext(Dispatchers.IO) {
            val baseAlbums = DemoCrateData.albums
            // Keep crate loading instantaneous; synthesize each WAV lazily on play (or pre-warm Track 1).
            val updatedAlbums = baseAlbums.map { album ->
                val updatedTracks = album.tracks.map { track ->
                    val existing = File(File(appContext.cacheDir, "demo_vinyl"), "demo_track_${track.id}.wav")
                    val resolvedUri = if (existing.isFile && existing.length() > 44L) {
                        Uri.fromFile(existing).toString()
                    } else {
                        track.contentUri
                    }
                    track.copy(
                        contentUri = resolvedUri,
                        filePath = if (resolvedUri.startsWith("file://")) existing.absolutePath else track.filePath,
                        isFavorite = track.id in favoriteIds || track.isFavorite
                    )
                }
                album.copy(tracks = updatedTracks)
            }
            val updatedTracks = updatedAlbums.flatMap { it.tracks }
            val artists = updatedTracks.groupBy { it.artist }.map { (artistName, artistTracks) ->
                ArtistCrate(
                    name = artistName,
                    albumCount = artistTracks.map { it.albumId }.distinct().size,
                    trackCount = artistTracks.size,
                    coverArtUri = artistTracks.firstOrNull()?.displayArtUri,
                    tracks = artistTracks
                )
            }.sortedBy { it.name.lowercase(Locale.ROOT) }
            val folders = updatedTracks.groupBy { it.folderName }.map { (folder, folderTracks) ->
                FolderCrate(
                    path = "/storage/emulated/0/Music/Vinyl/$folder",
                    displayName = folder,
                    trackCount = folderTracks.size,
                    coverArtUri = folderTracks.firstOrNull()?.displayArtUri,
                    tracks = folderTracks
                )
            }.sortedBy { it.displayName.lowercase(Locale.ROOT) }

            LibraryScanBundle(
                tracks = updatedTracks,
                albums = updatedAlbums,
                artists = artists,
                folders = folders,
                isDemo = true
            )
        }

    /**
     * Ensures a single demo track has a real synthesized local WAV file URI before playback.
     */
    suspend fun ensurePlayableTrackUri(track: Track): Track = withContext(Dispatchers.IO) {
        if (!track.isDemo || track.contentUri.startsWith("file://")) return@withContext track
        val (wavUri, wavFile) = DemoAudioSynthesizer.ensureDemoWavUri(
            context = appContext,
            trackId = track.id,
            durationMs = track.durationMs
        )
        track.copy(contentUri = wavUri, filePath = wavFile.absolutePath)
    }

    /**
     * Lazily inspects exact bitrate, sample rate, and bit depth via [MediaMetadataRetriever].
     */
    suspend fun loadTrackTechInfo(track: Track): AudioTechInfo? = withContext(Dispatchers.IO) {
        if (track.isDemo) return@withContext null
        techInfoCache[track.id]?.let { return@withContext it }

        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(appContext, Uri.parse(track.contentUri))
            val bitrateBps = retriever
                .extractMetadata(MediaMetadataRetriever.METADATA_KEY_BITRATE)
                ?.toIntOrNull() ?: 0
            val sampleRate = retriever
                .extractMetadata(MediaMetadataRetriever.METADATA_KEY_SAMPLERATE)
                ?.toIntOrNull() ?: track.sampleRateHz
            val bitDepth = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                retriever
                    .extractMetadata(MediaMetadataRetriever.METADATA_KEY_BITS_PER_SAMPLE)
                    ?.toIntOrNull()
                    ?.takeIf { it > 0 }
                    ?: inferDefaultBitDepth(track.mimeType, track.filePath, bitrateBps / 1000)
            } else {
                inferDefaultBitDepth(track.mimeType, track.filePath, bitrateBps / 1000)
            }

            val genre = retriever
                .extractMetadata(MediaMetadataRetriever.METADATA_KEY_GENRE)
                ?.trim()
                ?.takeIf { it.isNotBlank() && !it.equals("<unknown>", ignoreCase = true) }
                ?: track.genre

            val info = AudioTechInfo(
                bitrateKbps = if (bitrateBps > 0) bitrateBps / 1000 else track.bitrateKbps,
                sampleRateHz = sampleRate.coerceAtLeast(8000),
                bitDepth = bitDepth,
                genre = genre
            )
            techInfoCache[track.id] = info
            info
        } catch (_: Exception) {
            null
        } finally {
            runCatching { retriever.release() }
        }
    }

    /**
     * Returns true if [uriString] points to a readable local cover image (file or MediaStore).
     */
    suspend fun hasReadableLocalArtwork(uriString: String?): Boolean = withContext(Dispatchers.IO) {
        if (uriString.isNullOrBlank()) return@withContext false
        if (uriString.startsWith("file://")) {
            val file = File(uriString.removePrefix("file://"))
            return@withContext file.isFile && file.length() > 1024L
        }
        if (uriString.startsWith("/")) {
            val file = File(uriString)
            return@withContext file.isFile && file.length() > 1024L
        }
        artworkReadableCache[uriString]?.let { return@withContext it }

        val readable = try {
            val uri = Uri.parse(uriString)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val bmp = appContext.contentResolver.loadThumbnail(uri, Size(64, 64), null)
                val ok = bmp.width > 0 && bmp.height > 0
                bmp.recycle()
                ok
            } else {
                appContext.contentResolver.openInputStream(uri)?.use { it.read() != -1 } ?: false
            }
        } catch (_: Exception) {
            false
        }
        artworkReadableCache[uriString] = readable
        readable
    }

    /**
     * Extracts dominant & vibrant Material You seed colors from local cover art using [Palette],
     * caching results in both memory and Room.
     */
    suspend fun extractAlbumColors(
        albumId: Long,
        artworkUri: String?,
        forceRecompute: Boolean = false
    ): AlbumColors = withContext(Dispatchers.IO) {
        if (!forceRecompute) {
            colorMemoryCache[albumId]?.let { cached ->
                if (cached.vibrantColorArgb != null || cached.dominantColorArgb != null) {
                    return@withContext cached
                }
            }
            colorCacheDao.getByAlbumId(albumId)?.let { entity ->
                val colors = AlbumColors(entity.dominantColorArgb, entity.vibrantColorArgb)
                if (colors.vibrantColorArgb != null || colors.dominantColorArgb != null) {
                    colorMemoryCache[albumId] = colors
                    return@withContext colors
                }
            }
        }

        val bitmap = loadArtworkBitmap(artworkUri) ?: return@withContext AlbumColors(null, null)
        try {
            val palette = Palette.from(bitmap).maximumColorCount(16).generate()
            val dominant = palette.dominantSwatch?.rgb
            val vibrant = palette.vibrantSwatch?.rgb
                ?: palette.lightVibrantSwatch?.rgb
                ?: palette.darkVibrantSwatch?.rgb
                ?: palette.mutedSwatch?.rgb
                ?: dominant
            val colors = AlbumColors(dominant, vibrant)
            colorMemoryCache[albumId] = colors
            colorCacheDao.upsert(
                AlbumColorCacheEntity(
                    albumId = albumId,
                    dominantColorArgb = dominant,
                    vibrantColorArgb = vibrant,
                    updatedAtMs = System.currentTimeMillis()
                )
            )
            colors
        } finally {
            bitmap.recycle()
        }
    }

    private fun loadArtworkBitmap(artworkUri: String?): Bitmap? {
        if (artworkUri.isNullOrBlank()) return null
        return try {
            when {
                artworkUri.startsWith("file://") || artworkUri.startsWith("/") -> {
                    val path = artworkUri.removePrefix("file://")
                    decodeSampledFile(path, maxDim = 256)
                }
                else -> {
                    val uri = Uri.parse(artworkUri)
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        appContext.contentResolver.loadThumbnail(uri, Size(256, 256), null)
                    } else {
                        appContext.contentResolver.openInputStream(uri)?.use { stream ->
                            BitmapFactory.decodeStream(stream)
                        }
                    }
                }
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun decodeSampledFile(path: String, maxDim: Int): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(path, bounds)
        var sampleSize = 1
        while (bounds.outWidth / sampleSize > maxDim * 2 || bounds.outHeight / sampleSize > maxDim * 2) {
            sampleSize *= 2
        }
        val opts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        return BitmapFactory.decodeFile(path, opts)
    }

    private suspend fun preloadColorCache() {
        if (colorMemoryCache.isNotEmpty()) return
        runCatching {
            colorCacheDao.getAll().forEach { entity ->
                colorMemoryCache[entity.albumId] = AlbumColors(
                    dominantColorArgb = entity.dominantColorArgb,
                    vibrantColorArgb = entity.vibrantColorArgb
                )
            }
        }
    }

    companion object {
        fun buildLibrarySnapshot(
            tracks: List<Track>,
            colorLookup: Map<Long, AlbumColors> = emptyMap(),
            isDemo: Boolean = false
        ): LibraryScanBundle {
            val albums = tracks
                .groupBy { it.albumId }
                .map { (albumId, albumTracks) ->
                    val sorted = albumTracks.sortedWith(compareBy({ it.discNumber }, { it.trackNumber }, { it.title }))
                    val rep = sorted.first()
                    val colors = colorLookup[albumId]
                    AlbumCrate(
                        albumId = albumId,
                        title = rep.album,
                        artist = rep.artist,
                        year = sorted.maxOfOrNull { it.year } ?: 0,
                        albumArtUri = rep.albumArtUri,
                        resolvedArtPath = rep.resolvedArtPath,
                        remoteArtUrl = rep.remoteArtUrl,
                        tracks = sorted,
                        dominantColorArgb = colors?.dominantColorArgb,
                        vibrantColorArgb = colors?.vibrantColorArgb
                    )
                }
                .sortedBy { it.title.lowercase(Locale.ROOT) }

            val artists = tracks
                .groupBy { it.artist }
                .map { (artistName, artistTracks) ->
                    val sorted = artistTracks.sortedWith(compareBy({ it.album }, { it.discNumber }, { it.trackNumber }))
                    ArtistCrate(
                        name = artistName,
                        albumCount = sorted.map { it.albumId }.distinct().size,
                        trackCount = sorted.size,
                        coverArtUri = sorted.firstOrNull { !it.displayArtUri.isNullOrBlank() }?.displayArtUri,
                        tracks = sorted
                    )
                }
                .sortedBy { it.name.lowercase(Locale.ROOT) }

            val folders = tracks
                .groupBy { folderKeyFor(it) }
                .map { (folderPath, folderTracks) ->
                    val sorted = folderTracks.sortedWith(compareBy({ it.discNumber }, { it.trackNumber }, { it.title }))
                    val displayName = sorted.first().folderName.ifBlank {
                        File(folderPath).name.ifBlank { "Music" }
                    }
                    FolderCrate(
                        path = folderPath,
                        displayName = displayName,
                        trackCount = sorted.size,
                        coverArtUri = sorted.firstOrNull { !it.displayArtUri.isNullOrBlank() }?.displayArtUri,
                        tracks = sorted
                    )
                }
                .sortedBy { it.displayName.lowercase(Locale.ROOT) }

            return LibraryScanBundle(
                tracks = tracks.sortedWith(compareBy({ it.album.lowercase(Locale.ROOT) }, { it.discNumber }, { it.trackNumber })),
                albums = albums,
                artists = artists,
                folders = folders,
                isDemo = isDemo
            )
        }

        private fun folderKeyFor(track: Track): String {
            if (track.filePath.isNotBlank()) {
                File(track.filePath).parent?.let { if (it.isNotBlank()) return it }
            }
            return track.folderName.ifBlank { "Music" }
        }
    }

    private fun normalizeName(raw: String, fallback: String): String {
        val trimmed = raw.trim()
        return if (trimmed.isBlank() || trimmed.equals("<unknown>", ignoreCase = true)) {
            fallback
        } else {
            trimmed
        }
    }

    private fun deriveFolderName(filePath: String, relPath: String): String {
        if (filePath.isNotBlank()) {
            File(filePath).parentFile?.name?.takeIf { it.isNotBlank() }?.let { return it }
        }
        return relPath.trimEnd('/').substringAfterLast('/').ifBlank { "Music" }
    }

    private fun inferMimeFromPath(filePath: String): String {
        return when (filePath.substringAfterLast('.', "").lowercase(Locale.ROOT)) {
            "flac" -> "audio/flac"
            "wav" -> "audio/wav"
            "aiff", "aif" -> "audio/aiff"
            "m4a", "alac" -> "audio/mp4"
            "ogg" -> "audio/ogg"
            "opus" -> "audio/opus"
            else -> "audio/mpeg"
        }
    }

    private fun estimateBitrateKbps(fileSizeBytes: Long, durationMs: Long): Int {
        if (fileSizeBytes <= 0L || durationMs <= 0L) return 0
        return ((fileSizeBytes * 8L) / durationMs).toInt().coerceIn(32, 9999)
    }

    private fun inferDefaultBitDepth(mimeType: String, filePath: String, bitrateKbps: Int): Int {
        val lower = "$mimeType $filePath".lowercase(Locale.ROOT)
        val isLossless = lower.contains("flac") || lower.contains("wav") ||
            lower.contains("aiff") || lower.contains("alac")
        return if (isLossless && bitrateKbps > 1200) 24 else 16
    }
}
