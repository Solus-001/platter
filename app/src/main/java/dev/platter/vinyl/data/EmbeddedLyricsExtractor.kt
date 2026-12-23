package dev.platter.vinyl.data

import android.content.Context
import android.net.Uri
import java.io.BufferedInputStream
import java.io.ByteArrayInputStream
import java.io.EOFException
import java.io.InputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.charset.Charset
import java.util.Locale

/**
 * Lightweight, Scoped-Storage-safe embedded lyrics extractor for local audio files.
 *
 * Reads directly from `ContentResolver.openInputStream(contentUri)` without ever loading full
 * audio data into memory:
 * - **MP3**: ID3v2.2 / v2.3 / v2.4 `USLT` (and `ULT`) unsynchronized lyrics frame
 * - **FLAC**: `VORBIS_COMMENT` metadata block (`SYNCEDLYRICS`, `LYRICS`, `UNSYNCEDLYRICS`)
 * - **MP4 / M4A**: `moov -> udta -> meta -> ilst -> ©lyr -> data` atom
 */
object EmbeddedLyricsExtractor {

    private const val MAX_METADATA_BYTES = 2 * 1024 * 1024
    private val MP4_CONTAINERS = setOf("moov", "udta", "ilst")

    fun extract(context: Context, contentUri: String, mimeType: String = "", filePath: String = ""): String? {
        if (contentUri.isBlank() || contentUri.startsWith("demo://")) return null
        return try {
            val uri = Uri.parse(contentUri)
            val hint = "$mimeType $filePath".lowercase(Locale.ROOT)
            context.contentResolver.openInputStream(uri)?.use { rawStream ->
                extractFromStream(BufferedInputStream(rawStream, 16 * 1024), hint)
            }
        } catch (_: Exception) {
            null
        }
    }

    internal fun extractFromBytes(bytes: ByteArray, hintExtOrMime: String = ""): String? {
        return try {
            extractFromStream(ByteArrayInputStream(bytes), hintExtOrMime.lowercase(Locale.ROOT))
        } catch (_: Exception) {
            null
        }
    }

    private fun extractFromStream(stream: InputStream, hint: String): String? {
        if (stream.markSupported()) {
            stream.mark(12)
            val sniff = ByteArray(12)
            val read = readUpTo(stream, sniff, 0, sniff.size)
            stream.reset()
            if (read >= 4) {
                if (sniff[0] == 'f'.code.toByte() && sniff[1] == 'L'.code.toByte() &&
                    sniff[2] == 'a'.code.toByte() && sniff[3] == 'C'.code.toByte()
                ) {
                    return parseFlacLyrics(stream)
                }
                if (sniff[0] == 'I'.code.toByte() && sniff[1] == 'D'.code.toByte() &&
                    sniff[2] == '3'.code.toByte()
                ) {
                    return parseId3v2Lyrics(stream)
                }
                if (read >= 8 &&
                    sniff[4] == 'f'.code.toByte() && sniff[5] == 't'.code.toByte() &&
                    sniff[6] == 'y'.code.toByte() && sniff[7] == 'p'.code.toByte()
                ) {
                    return parseMp4Lyrics(stream)
                }
            }
        }

        return when {
            hint.contains("flac") -> parseFlacLyrics(stream)
            hint.contains("mp4") || hint.contains("m4a") || hint.contains("aac") -> parseMp4Lyrics(stream)
            hint.contains("mpeg") || hint.contains("mp3") -> parseId3v2Lyrics(stream)
            else -> null
        }
    }

    private fun parseId3v2Lyrics(stream: InputStream): String? {
        val header = readExact(stream, 10) ?: return null
        if (header[0] != 'I'.code.toByte() || header[1] != 'D'.code.toByte() || header[2] != '3'.code.toByte()) {
            return null
        }
        val majorVersion = header[3].toInt() and 0xFF
        if (majorVersion !in 2..4) return null
        val flags = header[5].toInt() and 0xFF
        val tagSize = decodeSynchsafeInt(header, 6)
        if (tagSize <= 0 || tagSize > MAX_METADATA_BYTES) return null

        val body = readExact(stream, tagSize) ?: return null
        var pos = 0

        // Skip extended header if flagged.
        if ((flags and 0x40) != 0 && pos + 4 <= body.size) {
            val extSize = if (majorVersion == 4) {
                decodeSynchsafeInt(body, pos)
            } else {
                decodeBigEndianInt(body, pos) + 4
            }
            pos += extSize.coerceAtLeast(0)
        }

        while (pos < body.size) {
            val frameHeaderSize = if (majorVersion == 2) 6 else 10
            if (pos + frameHeaderSize > body.size) break

            if (body[pos] == 0.toByte()) break // Padding

            val frameId = if (majorVersion == 2) {
                String(body, pos, 3, Charsets.ISO_8859_1)
            } else {
                String(body, pos, 4, Charsets.ISO_8859_1)
            }

            val frameSize = when (majorVersion) {
                2 -> ((body[pos + 3].toInt() and 0xFF) shl 16) or
                    ((body[pos + 4].toInt() and 0xFF) shl 8) or
                    (body[pos + 5].toInt() and 0xFF)
                3 -> decodeBigEndianInt(body, pos + 4)
                else -> decodeSynchsafeInt(body, pos + 4)
            }
            pos += frameHeaderSize
            if (frameSize <= 0 || pos + frameSize > body.size) break

            if (frameId == "USLT" || frameId == "ULT") {
                val decoded = decodeUsltFrame(body, pos, frameSize)
                if (!decoded.isNullOrBlank()) return decoded
            }
            pos += frameSize
        }
        return null
    }

    private fun decodeUsltFrame(buf: ByteArray, offset: Int, length: Int): String? {
        if (length < 5) return null
        val encoding = buf[offset].toInt() and 0xFF
        // Bytes offset+1..offset+3 are ISO-639-2 language code.
        var cursor = offset + 4
        val end = offset + length

        val charset: Charset = when (encoding) {
            0 -> Charsets.ISO_8859_1
            1 -> Charsets.UTF_16
            2 -> Charsets.UTF_16BE
            3 -> Charsets.UTF_8
            else -> Charsets.UTF_8
        }

        // Skip null-terminated content descriptor.
        if (encoding == 1 || encoding == 2) {
            while (cursor + 1 < end) {
                if (buf[cursor] == 0.toByte() && buf[cursor + 1] == 0.toByte()) {
                    cursor += 2
                    break
                }
                cursor += 2
            }
        } else {
            while (cursor < end) {
                if (buf[cursor] == 0.toByte()) {
                    cursor += 1
                    break
                }
                cursor += 1
            }
        }

        if (cursor >= end) return null
        return String(buf, cursor, end - cursor, charset)
            .trimEnd('\u0000')
            .trim()
            .takeIf { it.isNotBlank() }
    }

    private fun parseFlacLyrics(stream: InputStream): String? {
        val magic = readExact(stream, 4) ?: return null
        if (magic[0] != 'f'.code.toByte() || magic[1] != 'L'.code.toByte() ||
            magic[2] != 'a'.code.toByte() || magic[3] != 'C'.code.toByte()
        ) {
            return null
        }

        var isLast = false
        while (!isLast) {
            val blockHeader = readExact(stream, 4) ?: return null
            isLast = (blockHeader[0].toInt() and 0x80) != 0
            val blockType = blockHeader[0].toInt() and 0x7F
            val length = ((blockHeader[1].toInt() and 0xFF) shl 16) or
                ((blockHeader[2].toInt() and 0xFF) shl 8) or
                (blockHeader[3].toInt() and 0xFF)

            if (blockType == 4 && length in 8..MAX_METADATA_BYTES) {
                val block = readExact(stream, length) ?: return null
                return parseVorbisCommentLyrics(block)
            } else {
                skipFully(stream, length.toLong())
            }
        }
        return null
    }

    private fun parseVorbisCommentLyrics(block: ByteArray): String? {
        val buf = ByteBuffer.wrap(block).order(ByteOrder.LITTLE_ENDIAN)
        if (buf.remaining() < 8) return null

        val vendorLen = buf.int.toLong() and 0xFFFFFFFFL
        if (vendorLen > buf.remaining()) return null
        buf.position(buf.position() + vendorLen.toInt())

        if (buf.remaining() < 4) return null
        val commentCount = buf.int.toLong() and 0xFFFFFFFFL

        var synced: String? = null
        var lyrics: String? = null
        var unsynced: String? = null

        var i = 0L
        while (i < commentCount && buf.remaining() >= 4) {
            val len = buf.int.toLong() and 0xFFFFFFFFL
            if (len <= 0L || len > buf.remaining()) break
            val bytes = ByteArray(len.toInt())
            buf.get(bytes)
            val entry = String(bytes, Charsets.UTF_8)
            val eqIdx = entry.indexOf('=')
            if (eqIdx > 0) {
                val key = entry.substring(0, eqIdx).uppercase(Locale.ROOT)
                val value = entry.substring(eqIdx + 1).trim()
                if (value.isNotBlank()) {
                    when (key) {
                        "SYNCEDLYRICS" -> if (synced == null) synced = value
                        "LYRICS" -> if (lyrics == null) lyrics = value
                        "UNSYNCEDLYRICS" -> if (unsynced == null) unsynced = value
                    }
                }
            }
            i++
        }

        return synced ?: lyrics ?: unsynced
    }

    private fun parseMp4Lyrics(stream: InputStream): String? {
        return findMp4LyricsBox(stream, Long.MAX_VALUE)
    }

    private fun findMp4LyricsBox(stream: InputStream, bytesRemaining: Long): String? {
        var remaining = bytesRemaining
        val header = ByteArray(8)
        while (remaining >= 8L) {
            val read = readUpTo(stream, header, 0, 8)
            if (read < 8) return null
            remaining -= 8L

            var boxSize = (decodeBigEndianInt(header, 0).toLong() and 0xFFFFFFFFL)
            val type = String(header, 4, 4, Charsets.ISO_8859_1)
            var headerBytes = 8L

            if (boxSize == 1L) {
                if (remaining < 8L) return null
                val ext = readExact(stream, 8) ?: return null
                remaining -= 8L
                headerBytes = 16L
                boxSize = ByteBuffer.wrap(ext).order(ByteOrder.BIG_ENDIAN).long
            } else if (boxSize == 0L) {
                boxSize = remaining + headerBytes
            }

            val payloadSize = (boxSize - headerBytes).coerceAtLeast(0L)
            if (payloadSize > remaining) return null

            when {
                type in MP4_CONTAINERS -> {
                    val found = findMp4LyricsBox(stream, payloadSize)
                    if (!found.isNullOrBlank()) return found
                }
                type == "meta" -> {
                    if (payloadSize >= 4L) {
                        skipFully(stream, 4L) // version + flags
                        val found = findMp4LyricsBox(stream, payloadSize - 4L)
                        if (!found.isNullOrBlank()) return found
                    } else {
                        skipFully(stream, payloadSize)
                    }
                }
                type == "\u00A9lyr" -> {
                    if (payloadSize in 16..MAX_METADATA_BYTES) {
                        val payload = readExact(stream, payloadSize.toInt()) ?: return null
                        parseMp4DataAtom(payload)?.let { return it }
                    } else {
                        skipFully(stream, payloadSize)
                    }
                }
                else -> {
                    skipFully(stream, payloadSize)
                }
            }
            remaining -= payloadSize
        }
        return null
    }

    private fun parseMp4DataAtom(bytes: ByteArray): String? {
        var pos = 0
        while (pos + 8 <= bytes.size) {
            val size = decodeBigEndianInt(bytes, pos)
            val type = String(bytes, pos + 4, 4, Charsets.ISO_8859_1)
            if (size < 8 || pos + size > bytes.size) break
            if (type == "data" && size > 16) {
                val textStart = pos + 16 // 8B header + 4B type indicator + 4B locale
                val textLen = size - 16
                return String(bytes, textStart, textLen, Charsets.UTF_8)
                    .trim()
                    .takeIf { it.isNotBlank() }
            }
            pos += size
        }
        return null
    }

    private fun decodeSynchsafeInt(buf: ByteArray, offset: Int): Int {
        return ((buf[offset].toInt() and 0x7F) shl 21) or
            ((buf[offset + 1].toInt() and 0x7F) shl 14) or
            ((buf[offset + 2].toInt() and 0x7F) shl 7) or
            (buf[offset + 3].toInt() and 0x7F)
    }

    private fun decodeBigEndianInt(buf: ByteArray, offset: Int): Int {
        return ((buf[offset].toInt() and 0xFF) shl 24) or
            ((buf[offset + 1].toInt() and 0xFF) shl 16) or
            ((buf[offset + 2].toInt() and 0xFF) shl 8) or
            (buf[offset + 3].toInt() and 0xFF)
    }

    private fun readExact(stream: InputStream, count: Int): ByteArray? {
        val out = ByteArray(count)
        val read = readUpTo(stream, out, 0, count)
        return if (read == count) out else null
    }

    private fun readUpTo(stream: InputStream, dest: ByteArray, offset: Int, count: Int): Int {
        var total = 0
        while (total < count) {
            val n = stream.read(dest, offset + total, count - total)
            if (n < 0) break
            total += n
        }
        return total
    }

    private fun skipFully(stream: InputStream, count: Long) {
        var remaining = count
        val scratch = ByteArray(4096)
        while (remaining > 0L) {
            val skipped = stream.skip(remaining)
            if (skipped > 0L) {
                remaining -= skipped
            } else {
                val n = stream.read(scratch, 0, minOf(remaining, scratch.size.toLong()).toInt())
                if (n < 0) throw EOFException()
                remaining -= n
            }
        }
    }
}
