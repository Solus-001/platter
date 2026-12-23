package dev.platter.vinyl.data

import dev.platter.vinyl.model.LyricLine
import java.io.File

/**
 * Pure Kotlin parser and lookup engine for local `.lrc` synced lyric files.
 *
 * Supports:
 * - Standard centisecond `[mm:ss.xx]` and millisecond `[mm:ss.xxx]` tags
 * - Short decisecond `[mm:ss.x]` and whole-second `[mm:ss]` tags
 * - Multi-timestamp lines such as `[00:12.00][01:02.50]Chorus line`
 * - Optional `[offset:+/-ms]` metadata tag
 * - Enhanced inline word timestamps `<mm:ss.xx>` (stripped for clean line display)
 * - Unsorted input files (stably sorted by timestamp ascending)
 */
object LrcParser {

    private val TIMESTAMP_TAG_REGEX = Regex("""\[(\d{1,3}):([0-5]?\d)(?:[.:](\d{1,3}))?]""")
    private val OFFSET_TAG_REGEX = Regex("""^\s*\[offset:\s*([+-]?\d+)\s*]\s*$""", RegexOption.IGNORE_CASE)
    private val INLINE_TIME_TAG_REGEX = Regex("""<\d{1,3}:[0-5]?\d(?:[.:]\d{1,3})?>""")
    private val METADATA_LINE_REGEX = Regex("""^\s*\[[a-zA-Z]+:.*]\s*$""")

    /**
     * Parses raw `.lrc` text into a chronologically sorted list of [LyricLine] entries.
     */
    fun parse(lrcContent: String): List<LyricLine> {
        if (lrcContent.isBlank()) return emptyList()

        var offsetMs = 0L
        val rawEntries = mutableListOf<Pair<Long, String>>()

        lrcContent.lineSequence().forEach { rawLine ->
            val line = rawLine.trim().removePrefix("\uFEFF")
            if (line.isEmpty()) return@forEach

            OFFSET_TAG_REGEX.matchEntire(line)?.let { match ->
                offsetMs = match.groupValues[1].toLongOrNull() ?: 0L
                return@forEach
            }

            val timestampMatches = TIMESTAMP_TAG_REGEX.findAll(line).toList()
            if (timestampMatches.isEmpty()) {
                // Skip standard LRC metadata lines like [ar:...], [ti:...], [al:...] and comments.
                if (METADATA_LINE_REGEX.matches(line)) return@forEach
                return@forEach
            }

            val textStartIndex = timestampMatches.last().range.last + 1
            val cleanedText = line
                .substring(textStartIndex)
                .replace(INLINE_TIME_TAG_REGEX, "")
                .trim()

            if (cleanedText.isEmpty()) return@forEach

            timestampMatches.forEach { match ->
                val timestampMs = parseTimestampMs(
                    minutesText = match.groupValues[1],
                    secondsText = match.groupValues[2],
                    fractionText = match.groupValues[3]
                )
                rawEntries.add(timestampMs to cleanedText)
            }
        }

        if (rawEntries.isEmpty()) return emptyList()

        return rawEntries
            .map { (rawTs, text) ->
                val adjusted = (rawTs - offsetMs).coerceAtLeast(0L)
                LyricLine(timestampMs = adjusted, text = text)
            }
            .sortedBy { it.timestampMs }
    }

    /**
     * Binary-searches for the active lyric line index at [positionMs].
     *
     * Returns `-1` when [lines] is empty or playback has not yet reached the first line.
     * When multiple lines share the same timestamp, returns the last line at or before [positionMs].
     */
    fun findActiveIndex(lines: List<LyricLine>, positionMs: Long): Int {
        if (lines.isEmpty() || positionMs < lines.first().timestampMs) return -1

        var low = 0
        var high = lines.lastIndex
        var result = -1

        while (low <= high) {
            val mid = (low + high) ushr 1
            if (lines[mid].timestampMs <= positionMs) {
                result = mid
                low = mid + 1
            } else {
                high = mid - 1
            }
        }
        return result
    }

    /**
     * Parses plain unsynced lyrics text into [LyricLine] entries with `timestampMs = -1L`.
     */
    fun parsePlainLyrics(raw: String): List<LyricLine> {
        if (raw.isBlank()) return emptyList()
        return raw.lineSequence()
            .map { it.removePrefix("\uFEFF").trim() }
            .filter { line -> line.isNotEmpty() && !METADATA_LINE_REGEX.matches(line) }
            .map { LyricLine(timestampMs = -1L, text = it) }
            .toList()
    }

    /**
     * Parses lyrics automatically: returns synced `.lrc` lines (`isSynced = true`) when timestamp
     * tags are present, otherwise falls back to plain unsynced lines (`isSynced = false`).
     */
    fun parseAuto(raw: String): Pair<List<LyricLine>, Boolean> {
        val synced = parse(raw)
        if (synced.isNotEmpty()) return synced to true
        val plain = parsePlainLyrics(raw)
        return plain to false
    }

    /**
     * Finds a readable local `.lrc` or `.txt` lyrics file for [audioFilePath], checking:
     * 1. Sibling `<baseName>.lrc` / `.LRC`
     * 2. Sibling `<baseName>.txt` / `.TXT`
     * 3. `<parent>/Lyrics/<baseName>.lrc` / `.txt`
     * 4. `/storage/emulated/0/Lyrics/<artist> - <title>.lrc` / `.txt`
     */
    fun findLocalLyricsFile(
        audioFilePath: String,
        artist: String = "",
        title: String = ""
    ): File? {
        val candidates = mutableListOf<File>()

        if (audioFilePath.isNotBlank()) {
            val audioFile = File(audioFilePath)
            val parent = audioFile.parentFile
            val baseName = audioFile.nameWithoutExtension
            if (parent != null && baseName.isNotBlank()) {
                candidates.add(File(parent, "$baseName.lrc"))
                candidates.add(File(parent, "$baseName.LRC"))
                candidates.add(File(parent, "$baseName.txt"))
                candidates.add(File(parent, "$baseName.TXT"))
                val localLyricsDir = File(parent, "Lyrics")
                candidates.add(File(localLyricsDir, "$baseName.lrc"))
                candidates.add(File(localLyricsDir, "$baseName.txt"))
            }
        }

        val cleanArtist = sanitizeFileName(artist)
        val cleanTitle = sanitizeFileName(title)
        val globalLyricsDir = File("/storage/emulated/0/Lyrics")
        if (cleanArtist.isNotBlank() && cleanTitle.isNotBlank()) {
            candidates.add(File(globalLyricsDir, "$cleanArtist - $cleanTitle.lrc"))
            candidates.add(File(globalLyricsDir, "$cleanArtist - $cleanTitle.txt"))
        } else if (cleanTitle.isNotBlank()) {
            candidates.add(File(globalLyricsDir, "$cleanTitle.lrc"))
            candidates.add(File(globalLyricsDir, "$cleanTitle.txt"))
        }

        for (candidate in candidates) {
            try {
                if (candidate.isFile && candidate.canRead()) return candidate
            } catch (_: SecurityException) {
                // Skip unreadable directories safely.
            }
        }

        if (audioFilePath.isNotBlank()) {
            return findSiblingLrcFile(audioFilePath)
        }
        return null
    }

    /**
     * Loads and parses local `.lrc` / `.txt` lyrics for a track if present and readable.
     */
    fun loadLocalLyrics(
        audioFilePath: String,
        artist: String = "",
        title: String = ""
    ): Pair<List<LyricLine>, String> {
        val file = findLocalLyricsFile(audioFilePath, artist, title) ?: return emptyList<LyricLine>() to ""
        return try {
            val content = file.readText(Charsets.UTF_8)
            val (lines, isSynced) = parseAuto(content)
            if (lines.isEmpty()) {
                emptyList<LyricLine>() to ""
            } else {
                val label = if (isSynced) "Local .lrc" else "Local .txt"
                lines to label
            }
        } catch (_: Exception) {
            emptyList<LyricLine>() to ""
        }
    }

    private fun sanitizeFileName(raw: String): String {
        return raw.trim()
            .replace(Regex("""[\\/:*?"<>|]"""), "_")
            .takeIf { !it.equals("<unknown>", ignoreCase = true) }
            .orEmpty()
    }

    /**
     * Finds a readable sibling `.lrc` file next to [audioFilePath], e.g. `/Music/track.flac` -> `/Music/track.lrc`.
     */
    fun findSiblingLrcFile(audioFilePath: String): File? {
        if (audioFilePath.isBlank()) return null
        val audioFile = File(audioFilePath)
        val parent = audioFile.parentFile ?: return null
        val baseName = audioFile.nameWithoutExtension
        if (baseName.isBlank()) return null

        val direct = File(parent, "$baseName.lrc")
        if (direct.isFile && direct.canRead()) return direct

        val upper = File(parent, "$baseName.LRC")
        if (upper.isFile && upper.canRead()) return upper

        return try {
            parent.listFiles()?.firstOrNull { candidate ->
                candidate.isFile &&
                    candidate.canRead() &&
                    candidate.extension.equals("lrc", ignoreCase = true) &&
                    candidate.nameWithoutExtension.equals(baseName, ignoreCase = true)
            }
        } catch (_: SecurityException) {
            null
        }
    }

    /**
     * Loads and parses a sibling `.lrc` file for [audioFilePath] if present and readable.
     */
    fun loadSiblingLyrics(audioFilePath: String): List<LyricLine> {
        val file = findSiblingLrcFile(audioFilePath) ?: return emptyList()
        return try {
            parse(file.readText(Charsets.UTF_8))
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun parseTimestampMs(
        minutesText: String,
        secondsText: String,
        fractionText: String
    ): Long {
        val minutes = minutesText.toLongOrNull() ?: 0L
        val seconds = secondsText.toLongOrNull() ?: 0L
        val millis = when (fractionText.length) {
            0 -> 0L
            1 -> (fractionText.toLongOrNull() ?: 0L) * 100L
            2 -> (fractionText.toLongOrNull() ?: 0L) * 10L
            else -> fractionText.take(3).toLongOrNull() ?: 0L
        }
        return (minutes * 60L + seconds) * 1000L + millis
    }
}
