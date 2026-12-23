package dev.platter.vinyl.data

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.security.MessageDigest
import java.util.Locale

/**
 * Automated local-cache artwork fetcher for local audio files that are missing embedded or
 * MediaStore cover art.
 *
 * Audio playback remains strictly local-only; this fetcher only downloads cover images from:
 * 1. Primary: iTunes Search API (`album`, then `song` fallback), upgraded to `600x600bb`.
 * 2. Secondary: MusicBrainz recording search -> Cover Art Archive `front-500`.
 *
 * Downloads are stored under `context.filesDir/artwork_cache/<albumKey>.jpg` and negative misses
 * are cached in Room so repeated scans never spam external endpoints.
 */
class OnlineArtworkFetcher(
    context: Context,
    private val cacheDao: ArtworkFetchCacheDao
) {
    companion object {
        private const val CONNECT_TIMEOUT_MS = 5_000
        private const val READ_TIMEOUT_MS = 5_000
        private const val USER_AGENT = "PlatterVinylPlayer/1.0 (https://platter.vinyl.local)"
        private const val CACHE_DIR_NAME = "artwork_cache"
        private const val STATUS_FOUND = "FOUND"
        private const val STATUS_MISS = "MISS"
        private const val MISS_TTL_MS = 7L * 24L * 60L * 60L * 1000L
        private const val MAX_IMAGE_BYTES = 8 * 1024 * 1024
        private const val MIN_IMAGE_BYTES = 1024
        private const val MB_RATE_LIMIT_MS = 1_100L
        private val ITUNES_SIZE_REGEX = Regex("""\d+x\d+bb""")

        internal fun buildItunesSearchUrl(term: String, entity: String): String {
            val encoded = URLEncoder.encode(term, Charsets.UTF_8.name())
            return "https://itunes.apple.com/search?term=$encoded&media=music&entity=$entity&limit=3"
        }

        internal fun parseItunesArtworkUrl(
            jsonBody: String,
            entity: String,
            artist: String,
            titleOrAlbum: String
        ): String? {
            return try {
                val json = JSONObject(jsonBody)
                val results = json.optJSONArray("results") ?: return null
                val normArtist = artist.lowercase(Locale.ROOT)
                val normTarget = titleOrAlbum.lowercase(Locale.ROOT)

                var bestUrl: String? = null
                var bestScore = -1

                for (i in 0 until results.length()) {
                    val item = results.optJSONObject(i) ?: continue
                    val art100 = item.optString("artworkUrl100").takeIf { it.isNotBlank() } ?: continue
                    val itemArtist = item.optString("artistName").lowercase(Locale.ROOT)
                    val itemName = if (entity == "album") {
                        item.optString("collectionName").lowercase(Locale.ROOT)
                    } else {
                        item.optString("trackName").lowercase(Locale.ROOT)
                    }

                    var score = 0
                    if (normArtist.isNotBlank() && (itemArtist.contains(normArtist) || normArtist.contains(itemArtist))) {
                        score += 2
                    }
                    if (normTarget.isNotBlank() && (itemName.contains(normTarget) || normTarget.contains(itemName))) {
                        score += 2
                    }
                    if (score > bestScore) {
                        bestScore = score
                        bestUrl = upgradeItunesArtworkUrl(art100)
                    }
                }
                bestUrl
            } catch (_: Exception) {
                null
            }
        }

        internal fun upgradeItunesArtworkUrl(url: String): String {
            return if (ITUNES_SIZE_REGEX.containsMatchIn(url)) {
                url.replace(ITUNES_SIZE_REGEX, "600x600bb")
            } else {
                url
            }
        }

        internal fun buildMusicBrainzSearchUrl(
            artist: String,
            album: String,
            title: String
        ): String? {
            val parts = mutableListOf<String>()
            if (title.isNotBlank()) parts.add("recording:\"$title\"")
            if (artist.isNotBlank()) parts.add("artist:\"$artist\"")
            if (album.isNotBlank()) parts.add("release:\"$album\"")
            if (parts.isEmpty()) return null

            val encoded = URLEncoder.encode(parts.joinToString(" AND "), Charsets.UTF_8.name())
            return "https://musicbrainz.org/ws/2/recording/?query=$encoded&fmt=json&limit=3"
        }

        internal fun parseMusicBrainzCoverUrls(jsonBody: String): List<String> {
            return try {
                val urls = LinkedHashSet<String>()
                val json = JSONObject(jsonBody)
                val recordings = json.optJSONArray("recordings") ?: return emptyList()
                for (i in 0 until recordings.length()) {
                    val recording = recordings.optJSONObject(i) ?: continue
                    val releases = recording.optJSONArray("releases") ?: continue
                    for (r in 0 until releases.length()) {
                        val release = releases.optJSONObject(r) ?: continue
                        val mbid = release.optString("id").takeIf { it.isNotBlank() } ?: continue
                        urls.add("https://coverartarchive.org/release/$mbid/front-500")
                        if (urls.size >= 4) return urls.toList()
                    }
                }
                urls.toList()
            } catch (_: Exception) {
                emptyList()
            }
        }

        internal fun sanitizeMetadata(raw: String): String {
            val trimmed = raw.trim()
            val lower = trimmed.lowercase(Locale.ROOT)
            if (lower in setOf("<unknown>", "unknown", "unknown artist", "unknown album", "various artists")) {
                return ""
            }
            return trimmed
        }

        internal fun computeAlbumKey(artist: String, album: String): String {
            val normalized = "${artist.trim().lowercase(Locale.ROOT)}|${album.trim().lowercase(Locale.ROOT)}"
            val digest = MessageDigest.getInstance("SHA-256").digest(normalized.toByteArray(Charsets.UTF_8))
            return digest.take(12).joinToString("") { "%02x".format(it) }
        }
    }

    private val appContext = context.applicationContext
    private val cacheDir: File by lazy {
        File(appContext.filesDir, CACHE_DIR_NAME).apply { mkdirs() }
    }
    private val fetchMutex = Mutex()
    private val inFlightKeys = mutableSetOf<String>()

    @Volatile
    private var lastMusicBrainzRequestMs = 0L

    /**
     * Checks local cache (disk + Room) synchronously-fast on IO without making network calls.
     */
    suspend fun getCachedArtworkUri(artist: String, album: String): String? =
        withContext(Dispatchers.IO) {
            val key = buildAlbumKey(artist, album)
            val cached = cacheDao.getByKey(key) ?: return@withContext null
            if (cached.status == STATUS_FOUND && !cached.localFilePath.isNullOrBlank()) {
                val file = File(cached.localFilePath)
                if (file.isFile && file.length() > MIN_IMAGE_BYTES) {
                    return@withContext Uri.fromFile(file).toString()
                }
            }
            null
        }

    /**
     * Clears cached negative misses so a manual "Fetch Missing Covers" tap can retry everything.
     */
    suspend fun clearNegativeCache() = withContext(Dispatchers.IO) {
        cacheDao.clearMisses()
    }

    /**
     * Fetches, downloads, and caches missing cover art for an album/track, returning its local
     * `file://` URI string or `null` if unavailable or offline.
     */
    suspend fun fetchAndCacheArtwork(
        artist: String,
        album: String,
        trackTitle: String,
        forceRetryMiss: Boolean = false
    ): String? = withContext(Dispatchers.IO) {
        val cleanArtist = sanitizeMetadata(artist)
        val cleanAlbum = sanitizeMetadata(album)
        val cleanTitle = sanitizeMetadata(trackTitle)
        if (cleanArtist.isBlank() && cleanAlbum.isBlank() && cleanTitle.isBlank()) {
            return@withContext null
        }

        val albumKey = buildAlbumKey(cleanArtist.ifBlank { cleanTitle }, cleanAlbum.ifBlank { cleanTitle })

        val existing = cacheDao.getByKey(albumKey)
        if (existing != null) {
            if (existing.status == STATUS_FOUND && !existing.localFilePath.isNullOrBlank()) {
                val file = File(existing.localFilePath)
                if (file.isFile && file.length() > MIN_IMAGE_BYTES) {
                    return@withContext Uri.fromFile(file).toString()
                }
            } else if (!forceRetryMiss && existing.status == STATUS_MISS) {
                val ageMs = System.currentTimeMillis() - existing.checkedAtMs
                if (ageMs < MISS_TTL_MS) return@withContext null
            }
        }

        val acquired = fetchMutex.withLock {
            if (inFlightKeys.contains(albumKey)) {
                false
            } else {
                inFlightKeys.add(albumKey)
                true
            }
        }
        if (!acquired) return@withContext null

        try {
            val candidateUrls = buildList {
                searchItunesArtworkUrl(cleanArtist, cleanAlbum, cleanTitle)?.let(::add)
                addAll(searchMusicBrainzCoverUrls(cleanArtist, cleanAlbum, cleanTitle))
            }

            val targetFile = File(cacheDir, "$albumKey.jpg")
            for (imageUrl in candidateUrls) {
                if (downloadImage(imageUrl, targetFile)) {
                    cacheDao.upsert(
                        ArtworkFetchCacheEntity(
                            albumKey = albumKey,
                            localFilePath = targetFile.absolutePath,
                            status = STATUS_FOUND,
                            sourceUrl = imageUrl,
                            checkedAtMs = System.currentTimeMillis()
                        )
                    )
                    return@withContext Uri.fromFile(targetFile).toString()
                }
            }

            cacheDao.upsert(
                ArtworkFetchCacheEntity(
                    albumKey = albumKey,
                    localFilePath = null,
                    status = STATUS_MISS,
                    sourceUrl = null,
                    checkedAtMs = System.currentTimeMillis()
                )
            )
            null
        } catch (_: Exception) {
            // Offline or transient network failure: stay silent and do not crash playback.
            null
        } finally {
            fetchMutex.withLock { inFlightKeys.remove(albumKey) }
        }
    }

    private fun searchItunesArtworkUrl(
        artist: String,
        album: String,
        title: String
    ): String? {
        if (album.isNotBlank()) {
            val term = listOf(artist, album).filter { it.isNotBlank() }.joinToString(" ")
            val albumHit = queryItunes(term = term, entity = "album", artist = artist, titleOrAlbum = album)
            if (albumHit != null) return albumHit
        }
        val fallbackTerm = listOf(artist, title.ifBlank { album }).filter { it.isNotBlank() }.joinToString(" ")
        if (fallbackTerm.isBlank()) return null
        return queryItunes(term = fallbackTerm, entity = "song", artist = artist, titleOrAlbum = title)
    }

    private fun queryItunes(
        term: String,
        entity: String,
        artist: String,
        titleOrAlbum: String
    ): String? {
        val url = buildItunesSearchUrl(term, entity)
        val body = httpGetString(url) ?: return null
        return parseItunesArtworkUrl(body, entity, artist, titleOrAlbum)
    }

    private fun searchMusicBrainzCoverUrls(
        artist: String,
        album: String,
        title: String
    ): List<String> {
        val queryUrl = buildMusicBrainzSearchUrl(artist, album, title) ?: return emptyList()

        val now = System.currentTimeMillis()
        val elapsed = now - lastMusicBrainzRequestMs
        if (elapsed < MB_RATE_LIMIT_MS) {
            try {
                Thread.sleep(MB_RATE_LIMIT_MS - elapsed)
            } catch (_: InterruptedException) {
                return emptyList()
            }
        }
        lastMusicBrainzRequestMs = System.currentTimeMillis()

        val body = httpGetString(queryUrl) ?: return emptyList()
        return parseMusicBrainzCoverUrls(body)
    }

    private fun httpGetString(urlString: String): String? {
        var connection: HttpURLConnection? = null
        return try {
            connection = openFollowRedirects(urlString, maxRedirects = 3) ?: return null
            val code = connection.responseCode
            if (code !in 200..299) return null
            connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        } catch (_: Exception) {
            null
        } finally {
            connection?.disconnect()
        }
    }

    private fun downloadImage(urlString: String, targetFile: File): Boolean {
        var connection: HttpURLConnection? = null
        val tmpFile = File(targetFile.parentFile, "${targetFile.name}.tmp")
        return try {
            connection = openFollowRedirects(urlString, maxRedirects = 5) ?: return false
            val code = connection.responseCode
            if (code !in 200..299) return false

            val contentType = connection.contentType.orEmpty().lowercase(Locale.ROOT)
            if (contentType.isNotBlank() && !contentType.startsWith("image/") &&
                !contentType.contains("octet-stream")
            ) {
                return false
            }

            var totalBytes = 0
            var oversized = false
            connection.inputStream.use { input ->
                FileOutputStream(tmpFile).use { output ->
                    val buf = ByteArray(8192)
                    while (true) {
                        val read = input.read(buf)
                        if (read == -1) break
                        totalBytes += read
                        if (totalBytes > MAX_IMAGE_BYTES) {
                            oversized = true
                            break
                        }
                        output.write(buf, 0, read)
                    }
                }
            }

            if (oversized || totalBytes < MIN_IMAGE_BYTES) {
                tmpFile.delete()
                return false
            }

            if (!tmpFile.renameTo(targetFile)) {
                tmpFile.copyTo(targetFile, overwrite = true)
                tmpFile.delete()
            }
            true
        } catch (_: Exception) {
            tmpFile.delete()
            false
        } finally {
            connection?.disconnect()
        }
    }

    private fun openFollowRedirects(urlString: String, maxRedirects: Int): HttpURLConnection? {
        var currentUrl = urlString
        repeat(maxRedirects + 1) {
            val url = URL(currentUrl)
            val conn = (url.openConnection() as? HttpURLConnection) ?: return null
            conn.instanceFollowRedirects = false
            conn.connectTimeout = CONNECT_TIMEOUT_MS
            conn.readTimeout = READ_TIMEOUT_MS
            conn.requestMethod = "GET"
            conn.setRequestProperty("User-Agent", USER_AGENT)
            conn.setRequestProperty("Accept", "*/*")

            val status = conn.responseCode
            if (status in listOf(301, 302, 303, 307, 308)) {
                val location = conn.getHeaderField("Location")
                conn.disconnect()
                if (location.isNullOrBlank()) return null
                currentUrl = URL(url, location).toString()
            } else {
                return conn
            }
        }
        return null
    }

    fun buildAlbumKey(artist: String, album: String): String = computeAlbumKey(artist, album)
}
