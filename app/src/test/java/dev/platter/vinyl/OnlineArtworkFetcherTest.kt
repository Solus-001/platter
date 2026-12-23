package dev.platter.vinyl

import dev.platter.vinyl.data.OnlineArtworkFetcher
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class OnlineArtworkFetcherTest {

    @Test
    fun buildItunesSearchUrl_encodesQueryAndEntity() {
        val url = OnlineArtworkFetcher.buildItunesSearchUrl("Harbor & Reed Amber Horizons", "album")
        assertTrue(url.startsWith("https://itunes.apple.com/search?"))
        assertTrue(url.contains("media=music"))
        assertTrue(url.contains("entity=album"))
        assertTrue(url.contains("Harbor+%26+Reed+Amber+Horizons"))
    }

    @Test
    fun upgradeItunesArtworkUrl_upgradesThumbnailTo600() {
        val raw = "https://is1-ssl.mzstatic.com/image/thumb/Music126/v4/ab/cd/100x100bb.jpg"
        assertEquals(
            "https://is1-ssl.mzstatic.com/image/thumb/Music126/v4/ab/cd/600x600bb.jpg",
            OnlineArtworkFetcher.upgradeItunesArtworkUrl(raw)
        )
        val unchanged = "https://example.com/custom-cover.jpg"
        assertEquals(unchanged, OnlineArtworkFetcher.upgradeItunesArtworkUrl(unchanged))
    }

    @Test
    fun parseItunesArtworkUrl_picksBestMatchingAlbumAndHandlesInvalidJson() {
        val json = """
            {
              "resultCount": 2,
              "results": [
                {
                  "artistName": "Other Artist",
                  "collectionName": "Unrelated",
                  "artworkUrl100": "https://is1-ssl.mzstatic.com/image/thumb/wrong/100x100bb.jpg"
                },
                {
                  "artistName": "Harbor & Reed",
                  "collectionName": "Amber Horizons (Deluxe)",
                  "artworkUrl100": "https://is1-ssl.mzstatic.com/image/thumb/right/100x100bb.jpg"
                }
              ]
            }
        """.trimIndent()

        assertEquals(
            "https://is1-ssl.mzstatic.com/image/thumb/right/600x600bb.jpg",
            OnlineArtworkFetcher.parseItunesArtworkUrl(json, "album", "Harbor & Reed", "Amber Horizons")
        )
        assertNull(OnlineArtworkFetcher.parseItunesArtworkUrl("{not-json", "album", "A", "B"))
        assertNull(OnlineArtworkFetcher.parseItunesArtworkUrl("""{"results":[]}""", "song", "A", "B"))
    }

    @Test
    fun buildMusicBrainzSearchUrl_andParseCoverArtArchiveUrls() {
        assertNull(OnlineArtworkFetcher.buildMusicBrainzSearchUrl("", "", ""))

        val queryUrl = OnlineArtworkFetcher.buildMusicBrainzSearchUrl(
            artist = "Nora Halvorsen",
            album = "Midnight Pressing",
            title = "Cobalt Avenue"
        )!!
        assertTrue(queryUrl.startsWith("https://musicbrainz.org/ws/2/recording/?query="))
        assertTrue(queryUrl.contains("fmt=json"))

        val mbJson = """
            {
              "recordings": [
                {
                  "releases": [
                    { "id": "11111111-1111-1111-1111-111111111111" },
                    { "id": "22222222-2222-2222-2222-222222222222" },
                    { "id": "11111111-1111-1111-1111-111111111111" }
                  ]
                },
                {
                  "releases": [
                    { "id": "33333333-3333-3333-3333-333333333333" },
                    { "id": "44444444-4444-4444-4444-444444444444" },
                    { "id": "55555555-5555-5555-5555-555555555555" }
                  ]
                }
              ]
            }
        """.trimIndent()

        val covers = OnlineArtworkFetcher.parseMusicBrainzCoverUrls(mbJson)
        // Deduplicated and capped at 4 candidates
        assertEquals(
            listOf(
                "https://coverartarchive.org/release/11111111-1111-1111-1111-111111111111/front-500",
                "https://coverartarchive.org/release/22222222-2222-2222-2222-222222222222/front-500",
                "https://coverartarchive.org/release/33333333-3333-3333-3333-333333333333/front-500",
                "https://coverartarchive.org/release/44444444-4444-4444-4444-444444444444/front-500"
            ),
            covers
        )
        assertTrue(OnlineArtworkFetcher.parseMusicBrainzCoverUrls("invalid").isEmpty())
    }

    @Test
    fun sanitizeMetadata_andComputeAlbumKey_normalizeConsistently() {
        assertEquals("", OnlineArtworkFetcher.sanitizeMetadata("<unknown>"))
        assertEquals("", OnlineArtworkFetcher.sanitizeMetadata("Unknown Artist"))
        assertEquals("", OnlineArtworkFetcher.sanitizeMetadata("Various Artists"))
        assertEquals("Harbor & Reed", OnlineArtworkFetcher.sanitizeMetadata("  Harbor & Reed  "))

        val k1 = OnlineArtworkFetcher.computeAlbumKey("Harbor & Reed", "Amber Horizons")
        val k2 = OnlineArtworkFetcher.computeAlbumKey("  harbor & reed ", "AMBER HORIZONS ")
        val k3 = OnlineArtworkFetcher.computeAlbumKey("Maren Solis", "Ceramic Echoes")
        assertEquals(24, k1.length)
        assertEquals(k1, k2)
        assertNotEquals(k1, k3)
    }
}
