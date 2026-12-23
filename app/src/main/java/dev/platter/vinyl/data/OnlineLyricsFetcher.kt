package dev.platter.vinyl.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.security.MessageDigest
import java.util.Locale
import kotlin.math.abs

data class FetchedLyrics(
    val content: String,
    val isSynced: Boolean,
    val source: String
)

data class CachedLyricsResult(
    val content: String,
    val isSynced: Boolean,
    val source: String,
    val localFilePath: String
)

/**
 * Online lyrics lookup and permanent local downloader for local audio tracks missing on-device
 * `.lrc`, `.txt`, or embedded lyrics.
 *
 * Provider priority (keyless public endpoints):
 * 1. **LRCLIB** `/api/get` (exact match, prefers `syncedLyrics`)
 * 2. **LRCLIB** `/api/search` (best match preferring synced lyrics + closest duration)
 * 3. **lyrics.ovh** `/v1/<artist>/<title>` (plain lyrics fallback)
 *
 * Downloaded lyrics are saved permanently under `context.filesDir/lyrics_cache/<trackKey>.lrc`
 * (or `.txt`), and negative misses are cached in Room (7-day TTL) to prevent repeat lookups.
 */
class OnlineLyricsFetcher(
    context: Context,
    private val cacheDao: LyricsCacheDao
) {
    private val appContext = context.applicationContext
    private val cacheDir: File by lazy {
        File(appContext.filesDir, CACHE_DIR_NAME).apply { mkdirs() }
    }
    private val fetchMutex = Mutex()
    private val inFlightKeys = mutableSetOf<String>()

    companion object {
        private const val CONNECT_TIMEOUT_MS = 5_000
        private const val READ_TIMEOUT_MS = 5_000
        private const val USER_AGENT = "Platter/1.0.0 (https://github.com/Solus-001/platter)"
        private const val CACHE_DIR_NAME = "lyrics_cache"
        private const val STATUS_FOUND = "FOUND"
        private const val STATUS_MISS = "MISS"
        private const val MISS_TTL_MS = 7L * 24L * 60L * 60L * 1000L

        internal fun computeTrackKey(artist: String, title: String, album: String): String {
            val normalized = listOf(artist, title, album)
                .joinToString("|") { it.trim().lowercase(Locale.ROOT) }
            val digest = MessageDigest.getInstance("SHA-256")
                .digest(normalized.toByteArray(Charsets.UTF_8))
            return digest.take(12).joinToString("") { "%02x".format(it) }
        }

        internal fun sanitizeQueryPart(raw: String): String {
            val trimmed = raw.trim()
            val lower = trimmed.lowercase(Locale.ROOT)
            if (lower in setOf("<unknown>", "unknown", "unknown artist", "unknown album")) {
                return ""
            }
            return trimmed
        }

        internal fun buildLrclibGetUrl(
            artist: String,
            title: String,
            album: String,
            durationSec: Int
        ): String {
            val params = buildList {
                add("artist_name=${encodeQuery(artist)}")
                add("track_name=${encodeQuery(title)}")
                if (album.isNotBlank()) add("album_name=${encodeQuery(album)}")
                if (durationSec > 0) add("duration=$durationSec")
            }.joinToString("&")
            return "https://lrclib.net/api/get?$params"
        }

        internal fun buildLrclibSearchUrl(artist: String, title: String): String {
            val query = listOf(artist, title).filter { it.isNotBlank() }.joinToString(" ")
            return "https://lrclib.net/api/search?q=${encodeQuery(query)}"
        }

        internal fun buildLyricsOvhUrl(artist: String, title: String): String {
            return "https://api.lyrics.ovh/v1/${encodePathSegment(artist)}/${encodePathSegment(title)}"
        }

        internal fun parseLrclibGetResponse(jsonBody: String): FetchedLyrics? {
            return try {
                val obj = JSONObject(jsonBody)
                extractLrclibObject(obj)
            } catch (_: Exception) {
                null
            }
        }

        internal fun parseLrclibSearchResponse(
            jsonBody: String,
            targetDurationSec: Int = 0
        ): FetchedLyrics? {
            return try {
                val arr = JSONArray(jsonBody)
                var best: FetchedLyrics? = null
                var bestScore = Int.MIN_VALUE

                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val candidate = extractLrclibObject(obj) ?: continue
                    val durSec = obj.optDouble("duration", 0.0).toInt()
                    var score = if (candidate.isSynced) 100 else 20
                    if (targetDurationSec > 0 && durSec > 0) {
                        val diff = abs(durSec - targetDurationSec)
                        score -= diff.coerceAtMost(60)
                    }
                    if (score > bestScore) {
                        bestScore = score
                        best = candidate
                    }
                }
                best
            } catch (_: Exception) {
                null
            }
        }

        internal fun parseLyricsOvhResponse(jsonBody: String): FetchedLyrics? {
            return try {
                val obj = JSONObject(jsonBody)
                val lyrics = obj.optString("lyrics").trim()
                if (lyrics.isNotBlank()) {
                    FetchedLyrics(content = lyrics, isSynced = false, source = "Downloaded")
                } else {
                    null
                }
            } catch (_: Exception) {
                null
            }
        }

        private fun extractLrclibObject(obj: JSONObject): FetchedLyrics? {
            if (obj.optBoolean("instrumental", false)) return null
            val synced = obj.optString("syncedLyrics")
                .takeIf { it.isNotBlank() && it != "null" }
            if (synced != null) {
                return FetchedLyrics(content = synced.trim(), isSynced = true, source = "Downloaded")
            }
            val plain = obj.optString("plainLyrics")
                .takeIf { it.isNotBlank() && it != "null" }
            if (plain != null) {
                return FetchedLyrics(content = plain.trim(), isSynced = false, source = "Downloaded")
            }
            return null
        }

        private fun encodeQuery(value: String): String =
            URLEncoder.encode(value, Charsets.UTF_8.name())

        private fun encodePathSegment(value: String): String =
            URLEncoder.encode(value, Charsets.UTF_8.name()).replace("+", "%20")
    }

    /**
     * Fast local-only cache lookup (Room + `filesDir/lyrics_cache/`). Zero network calls.
     */
    suspend fun getCachedLyrics(artist: String, title: String, album: String): CachedLyricsResult? =
        withContext(Dispatchers.IO) {
            val cleanArtist = sanitizeQueryPart(artist)
            val cleanTitle = sanitizeQueryPart(title)
            val cleanAlbum = sanitizeQueryPart(album)
            val key = computeTrackKey(cleanArtist, cleanTitle, cleanAlbum)
            val entry = cacheDao.getByKey(key) ?: return@withContext null
            if (entry.status == STATUS_FOUND && !entry.localFilePath.isNullOrBlank()) {
                val file = File(entry.localFilePath)
                if (file.isFile && file.length() > 0L) {
                    val content = runCatching { file.readText(Charsets.UTF_8) }.getOrNull()
                    if (!content.isNullOrBlank()) {
                        return@withContext CachedLyricsResult(
                            content = content,
                            isSynced = entry.isSynced,
                            source = entry.source ?: "Downloaded",
                            localFilePath = file.absolutePath
                        )
                    }
                }
            }
            null
        }

    /**
     * Searches LRCLIB (get -> search) then lyrics.ovh, downloads lyrics permanently to local
     * cache, and caches misses in Room (7-day TTL). Returns `null` on miss or offline.
     */
    suspend fun fetchAndSaveLyrics(
        artist: String,
        title: String,
        album: String,
        durationMs: Long,
        forceRetryMiss: Boolean = false
    ): CachedLyricsResult? = withContext(Dispatchers.IO) {
        val cleanArtist = sanitizeQueryPart(artist)
        val cleanTitle = sanitizeQueryPart(title)
        val cleanAlbum = sanitizeQueryPart(album)
        if (cleanTitle.isBlank()) return@withContext null

        val key = computeTrackKey(cleanArtist, cleanTitle, cleanAlbum)
        val existing = cacheDao.getByKey(key)
        if (existing != null) {
            if (existing.status == STATUS_FOUND && !existing.localFilePath.isNullOrBlank()) {
                val file = File(existing.localFilePath)
                if (file.isFile && file.length() > 0L) {
                    val content = runCatching { file.readText(Charsets.UTF_8) }.getOrNull()
                    if (!content.isNullOrBlank()) {
                        return@withContext CachedLyricsResult(
                            content = content,
                            isSynced = existing.isSynced,
                            source = existing.source ?: "Downloaded",
                            localFilePath = file.absolutePath
                        )
                    }
                }
            } else if (!forceRetryMiss && existing.status == STATUS_MISS) {
                val ageMs = System.currentTimeMillis() - existing.checkedAtMs
                if (ageMs < MISS_TTL_MS) return@withContext null
            }
        }

        val acquired = fetchMutex.withLock {
            if (inFlightKeys.contains(key)) false else {
                inFlightKeys.add(key)
                true
            }
        }
        if (!acquired) return@withContext null

        try {
            val durationSec = (durationMs / 1000L).toInt().coerceAtLeast(0)
            var sawNetworkError = false

            val fetched = run {
                val exact = if (cleanArtist.isNotBlank()) {
                    when (val res = httpGet(buildLrclibGetUrl(cleanArtist, cleanTitle, cleanAlbum, durationSec))) {
                        is HttpResult.Ok -> parseLrclibGetResponse(res.body)
                        is HttpResult.NetworkError -> {
                            sawNetworkError = true
                            null
                        }
                        is HttpResult.NotFound -> null
                    }
                } else null
                if (exact != null) return@run exact

                val search = when (val res = httpGet(buildLrclibSearchUrl(cleanArtist, cleanTitle))) {
                    is HttpResult.Ok -> parseLrclibSearchResponse(res.body, durationSec)
                    is HttpResult.NetworkError -> {
                        sawNetworkError = true
                        null
                    }
                    is HttpResult.NotFound -> null
                }
                if (search != null) return@run search

                if (cleanArtist.isNotBlank()) {
                    when (val res = httpGet(buildLyricsOvhUrl(cleanArtist, cleanTitle))) {
                        is HttpResult.Ok -> parseLyricsOvhResponse(res.body)
                        is HttpResult.NetworkError -> {
                            sawNetworkError = true
                            null
                        }
                        is HttpResult.NotFound -> null
                    }
                } else null
            }

            if (fetched != null) {
                val ext = if (fetched.isSynced) "lrc" else "txt"
                val target = File(cacheDir, "$key.$ext")
                val tmp = File(cacheDir, "$key.$ext.tmp")
                tmp.writeText(fetched.content, Charsets.UTF_8)
                if (!tmp.renameTo(target)) {
                    tmp.copyTo(target, overwrite = true)
                    tmp.delete()
                }
                cacheDao.upsert(
                    LyricsCacheEntity(
                        trackKey = key,
                        localFilePath = target.absolutePath,
                        isSynced = fetched.isSynced,
                        status = STATUS_FOUND,
                        source = fetched.source,
                        checkedAtMs = System.currentTimeMillis()
                    )
                )
                return@withContext CachedLyricsResult(
                    content = fetched.content,
                    isSynced = fetched.isSynced,
                    source = fetched.source,
                    localFilePath = target.absolutePath
                )
            }

            if (!sawNetworkError) {
                cacheDao.upsert(
                    LyricsCacheEntity(
                        trackKey = key,
                        localFilePath = null,
                        isSynced = false,
                        status = STATUS_MISS,
                        source = null,
                        checkedAtMs = System.currentTimeMillis()
                    )
                )
            }
            null
        } catch (_: Exception) {
            null
        } finally {
            fetchMutex.withLock { inFlightKeys.remove(key) }
        }
    }

    private sealed interface HttpResult {
        data class Ok(val body: String) : HttpResult
        data object NotFound : HttpResult
        data object NetworkError : HttpResult
    }

    private fun httpGet(urlString: String): HttpResult {
        var connection: HttpURLConnection? = null
        return try {
            val conn = (URL(urlString).openConnection() as? HttpURLConnection)
                ?: return HttpResult.NetworkError
            connection = conn
            conn.connectTimeout = CONNECT_TIMEOUT_MS
            conn.readTimeout = READ_TIMEOUT_MS
            conn.instanceFollowRedirects = true
            conn.requestMethod = "GET"
            conn.setRequestProperty("User-Agent", USER_AGENT)
            conn.setRequestProperty("Accept", "application/json")

            val code = conn.responseCode
            when (code) {
                in 200..299 -> {
                    val body = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                    HttpResult.Ok(body)
                }
                404 -> HttpResult.NotFound
                else -> HttpResult.NotFound
            }
        } catch (_: IOException) {
            HttpResult.NetworkError
        } catch (_: Exception) {
            HttpResult.NetworkError
        } finally {
            connection?.disconnect()
        }
    }
}
