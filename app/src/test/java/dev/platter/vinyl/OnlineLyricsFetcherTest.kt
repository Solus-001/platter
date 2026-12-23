package dev.platter.vinyl

import dev.platter.vinyl.data.LrcParser
import dev.platter.vinyl.data.OnlineLyricsFetcher
import dev.platter.vinyl.model.LyricLine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class OnlineLyricsFetcherTest {

    @Test
    fun buildUrls_encodeParamsProperly() {
        val getUrl = OnlineLyricsFetcher.buildLrclibGetUrl(
            artist = "Harbor & Reed",
            title = "Sunlit Needle",
            album = "Amber Horizons",
            durationSec = 234
        )
        assertTrue(getUrl.startsWith("https://lrclib.net/api/get?"))
        assertTrue(getUrl.contains("artist_name=Harbor+%26+Reed"))
        assertTrue(getUrl.contains("track_name=Sunlit+Needle"))
        assertTrue(getUrl.contains("album_name=Amber+Horizons"))
        assertTrue(getUrl.contains("duration=234"))

        val searchUrl = OnlineLyricsFetcher.buildLrclibSearchUrl("Nora Halvorsen", "Cobalt Avenue")
        assertTrue(searchUrl.startsWith("https://lrclib.net/api/search?q="))

        val ovhUrl = OnlineLyricsFetcher.buildLyricsOvhUrl("Harbor & Reed", "Sunlit Needle")
        assertTrue(ovhUrl.startsWith("https://api.lyrics.ovh/v1/"))
        assertTrue(ovhUrl.contains("Sunlit%20Needle"))
    }

    @Test
    fun parseLrclibGetResponse_prefersSyncedAndSkipsInstrumental() {
        val syncedJson = """
            {
              "instrumental": false,
              "syncedLyrics": "[00:05.00]Hello warm wax\n[00:12.50]Needle drops softly",
              "plainLyrics": "Hello warm wax\nNeedle drops softly"
            }
        """.trimIndent()
        val synced = OnlineLyricsFetcher.parseLrclibGetResponse(syncedJson)!!
        assertTrue(synced.isSynced)
        assertEquals("Downloaded", synced.source)
        assertTrue(synced.content.contains("[00:05.00]"))

        val plainOnlyJson = """
            {
              "instrumental": false,
              "syncedLyrics": null,
              "plainLyrics": "Line one\nLine two"
            }
        """.trimIndent()
        val plain = OnlineLyricsFetcher.parseLrclibGetResponse(plainOnlyJson)!!
        assertFalse(plain.isSynced)
        assertEquals("Line one\nLine two", plain.content)

        val instrumentalJson = """
            {
              "instrumental": true,
              "syncedLyrics": "[00:01.00]Should skip"
            }
        """.trimIndent()
        assertNull(OnlineLyricsFetcher.parseLrclibGetResponse(instrumentalJson))
        assertNull(OnlineLyricsFetcher.parseLrclibGetResponse("{bad-json"))
    }

    @Test
    fun parseLrclibSearchResponse_prefersSyncedAndClosestDuration() {
        val arrJson = """
            [
              {
                "duration": 240,
                "instrumental": false,
                "plainLyrics": "Plain exact duration"
              },
              {
                "duration": 310,
                "instrumental": false,
                "syncedLyrics": "[00:01.00]Synced far duration"
              },
              {
                "duration": 242,
                "instrumental": false,
                "syncedLyrics": "[00:01.00]Synced best match"
              }
            ]
        """.trimIndent()
        val best = OnlineLyricsFetcher.parseLrclibSearchResponse(arrJson, targetDurationSec = 240)!!
        assertTrue(best.isSynced)
        assertTrue(best.content.contains("Synced best match"))
        assertNull(OnlineLyricsFetcher.parseLrclibSearchResponse("not-an-array", 240))
    }

    @Test
    fun parseLyricsOvhResponse_handlesValidEmptyAndInvalid() {
        val ok = OnlineLyricsFetcher.parseLyricsOvhResponse("""{"lyrics":"First verse\nSecond verse"}""")!!
        assertFalse(ok.isSynced)
        assertEquals("Downloaded", ok.source)
        assertEquals("First verse\nSecond verse", ok.content)

        assertNull(OnlineLyricsFetcher.parseLyricsOvhResponse("""{"lyrics":"   "}"""))
        assertNull(OnlineLyricsFetcher.parseLyricsOvhResponse("""{"error":"No lyrics found"}"""))
    }

    @Test
    fun plainLyricsAndCacheKey_workDeterministically() {
        val lines = LrcParser.parsePlainLyrics("First verse\n\nSecond verse\r\n  Third verse  ")
        assertEquals(
            listOf(
                LyricLine(-1L, "First verse"),
                LyricLine(-1L, "Second verse"),
                LyricLine(-1L, "Third verse")
            ),
            lines
        )

        val (syncedLines, syncedFlag) = LrcParser.parseAuto("[00:03.00]Synced line")
        assertTrue(syncedFlag)
        assertEquals(listOf(LyricLine(3_000L, "Synced line")), syncedLines)
        val (plainLines, plainFlag) = LrcParser.parseAuto("Plain line A\nPlain line B")
        assertFalse(plainFlag)
        assertTrue(plainLines.all { it.timestampMs == -1L })
        assertEquals(2, plainLines.size)

        val k1 = OnlineLyricsFetcher.computeTrackKey("Harbor & Reed", "Sunlit Needle", "Amber Horizons")
        val k2 = OnlineLyricsFetcher.computeTrackKey("  harbor & reed ", "SUNLIT NEEDLE", "amber horizons ")
        val k3 = OnlineLyricsFetcher.computeTrackKey("Nora Halvorsen", "Cobalt Avenue", "Midnight Pressing")
        assertEquals(24, k1.length)
        assertEquals(k1, k2)
        assertNotEquals(k1, k3)
        assertEquals("", OnlineLyricsFetcher.sanitizeQueryPart("<unknown>"))
        assertEquals("Solus", OnlineLyricsFetcher.sanitizeQueryPart("  Solus  "))
    }
}
