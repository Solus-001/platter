package dev.platter.vinyl

import dev.platter.vinyl.data.LrcParser
import dev.platter.vinyl.model.LyricLine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.io.path.createTempDirectory

class LrcParserTest {

    @Test
    fun parse_supportsCentisecondMillisecondAndWholeSecondTimestamps() {
        val lrc = """
            [ti:Sunlit Needle]
            [ar:Harbor & Reed]
            [al:Amber Horizons]
            [00:05]Whole second intro
            [00:12.3]Decisecond line
            [00:18.45]Centisecond line
            [01:02.789]Millisecond line
            [02:10.05]Inline <02:10.50>cleaned <02:11.00>words
        """.trimIndent()

        val parsed = LrcParser.parse(lrc)
        assertEquals(5, parsed.size)
        assertEquals(LyricLine(5_000L, "Whole second intro"), parsed[0])
        assertEquals(LyricLine(12_300L, "Decisecond line"), parsed[1])
        assertEquals(LyricLine(18_450L, "Centisecond line"), parsed[2])
        assertEquals(LyricLine(62_789L, "Millisecond line"), parsed[3])
        assertEquals(LyricLine(130_050L, "Inline cleaned words"), parsed[4])
    }

    @Test
    fun parse_expandsMultiTimestampLinesAndSortsUnsortedInput() {
        val lrc = """
            [01:30.00]Later verse
            [00:15.00][01:00.25]Repeating chorus
            [00:04.50]Opening line
        """.trimIndent()

        val parsed = LrcParser.parse(lrc)
        assertEquals(
            listOf(
                LyricLine(4_500L, "Opening line"),
                LyricLine(15_000L, "Repeating chorus"),
                LyricLine(60_250L, "Repeating chorus"),
                LyricLine(90_000L, "Later verse")
            ),
            parsed
        )
    }

    @Test
    fun parse_appliesOffsetAndClampsAtZero() {
        val lrc = """
            [offset:1500]
            [00:01.00]Too early after shift
            [00:05.00]Shifted earlier
        """.trimIndent()

        val parsed = LrcParser.parse(lrc)
        assertEquals(
            listOf(
                LyricLine(0L, "Too early after shift"),
                LyricLine(3_500L, "Shifted earlier")
            ),
            parsed
        )
    }

    @Test
    fun parse_handlesBlankBomAndEmptyTextLines() {
        assertTrue(LrcParser.parse("").isEmpty())
        assertTrue(LrcParser.parse("   \n  ").isEmpty())

        val parsed = LrcParser.parse("\uFEFF[00:02.00]   \n\uFEFF[00:03.20]First real line\n[invalid]")
        assertEquals(listOf(LyricLine(3_200L, "First real line")), parsed)
    }

    @Test
    fun findActiveIndex_binarySearchBoundariesAndDuplicates() {
        val lines = listOf(
            LyricLine(10_000L, "Line 0"),
            LyricLine(20_000L, "Line 1"),
            LyricLine(20_000L, "Line 2 (same ts)"),
            LyricLine(45_000L, "Line 3"),
            LyricLine(90_000L, "Line 4")
        )

        assertEquals(-1, LrcParser.findActiveIndex(emptyList(), 5_000L))
        assertEquals(-1, LrcParser.findActiveIndex(lines, 0L))
        assertEquals(-1, LrcParser.findActiveIndex(lines, 9_999L))
        assertEquals(0, LrcParser.findActiveIndex(lines, 10_000L))
        assertEquals(0, LrcParser.findActiveIndex(lines, 19_999L))
        // Duplicate timestamps resolve to the last matching entry at or before positionMs
        assertEquals(2, LrcParser.findActiveIndex(lines, 20_000L))
        assertEquals(2, LrcParser.findActiveIndex(lines, 44_999L))
        assertEquals(3, LrcParser.findActiveIndex(lines, 45_000L))
        assertEquals(4, LrcParser.findActiveIndex(lines, 90_000L))
        assertEquals(4, LrcParser.findActiveIndex(lines, 300_000L))
    }

    @Test
    fun findSiblingLrcFile_andLoadSiblingLyrics() {
        val dir = createTempDirectory("platter_lrc_test").toFile()
        try {
            val audio = File(dir, "01 - Sunlit Needle.flac").apply { writeText("audio") }
            assertNull(LrcParser.findSiblingLrcFile(audio.absolutePath))
            assertTrue(LrcParser.loadSiblingLyrics(audio.absolutePath).isEmpty())

            val lrc = File(dir, "01 - Sunlit Needle.lrc").apply {
                writeText("[00:01.00]Hello wax\n[00:04.50]Warm groove")
            }
            assertEquals(lrc.absolutePath, LrcParser.findSiblingLrcFile(audio.absolutePath)?.absolutePath)
            assertEquals(
                listOf(
                    LyricLine(1_000L, "Hello wax"),
                    LyricLine(4_500L, "Warm groove")
                ),
                LrcParser.loadSiblingLyrics(audio.absolutePath)
            )
        } finally {
            dir.deleteRecursively()
        }
    }
}
