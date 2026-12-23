package dev.platter.vinyl

import dev.platter.vinyl.model.DarkModePreference
import dev.platter.vinyl.model.DemoCrateData
import dev.platter.vinyl.model.PlatterActions
import dev.platter.vinyl.model.PlatterMeta
import dev.platter.vinyl.model.ThemeSource
import dev.platter.vinyl.model.Track
import dev.platter.vinyl.ui.crates.buildArtistCatalog
import dev.platter.vinyl.widget.PlatterWidgetUpdater
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class ArtistPlaylistsAndWidgetTest {

    @Test
    fun buildArtistCatalog_matchesTracksAlbumsAndCratesCaseInsensitively() {
        val catalog = buildArtistCatalog(
            artistName = "  harbor & reed ",
            allTracks = DemoCrateData.tracks,
            allAlbums = DemoCrateData.albums,
            allUserCrates = DemoCrateData.userCrates
        )

        assertEquals(6, catalog.tracks.size)
        assertTrue(catalog.tracks.all { it.artist.equals("Harbor & Reed", ignoreCase = true) })
        assertEquals(listOf("Amber Horizons"), catalog.albums.map { it.title })
        assertTrue(catalog.totalDurationMs > 0L)

        // Both "Late Night Side B" (-1004L) and "Sunday Morning Coffee" (-1001L) and "Hi-Res Showcases" (-1002L) feature Harbor & Reed
        val crateNames = catalog.matchingCrates.map { it.crate.name }
        assertTrue(crateNames.contains("Late Night Side B"))
        assertTrue(crateNames.contains("Sunday Morning Coffee"))
        assertTrue(crateNames.contains("Hi-Res Showcases"))
        assertTrue(catalog.matchingCrates.all { it.matchingArtistTrackCount >= 1 && it.tracks.isNotEmpty() })

        val emptyCatalog = buildArtistCatalog(
            artistName = "Nonexistent Quartet",
            allTracks = DemoCrateData.tracks,
            allAlbums = DemoCrateData.albums,
            allUserCrates = DemoCrateData.userCrates
        )
        assertTrue(emptyCatalog.tracks.isEmpty())
        assertTrue(emptyCatalog.albums.isEmpty())
        assertTrue(emptyCatalog.matchingCrates.isEmpty())
        assertEquals(0L, emptyCatalog.totalDurationMs)
    }

    @Test
    fun platterActions_exposesSeparateOrderedAndShuffledCallbacks() {
        var orderedArgs: Pair<List<Track>, Int>? = null
        var shuffledArgs: List<Track>? = null
        val sample = DemoCrateData.albums.first().tracks

        val actions = PlatterActions(
            onPlayOrdered = { list, idx -> orderedArgs = list to idx },
            onPlayShuffled = { list -> shuffledArgs = list }
        )

        actions.onPlayOrdered(sample, 2)
        actions.onPlayShuffled(sample)

        assertEquals(sample to 2, orderedArgs)
        assertEquals(sample, shuffledArgs)
    }

    @Test
    fun widgetUpdater_formatsStatusResolvesAllThemesAndDefines16x16Masks() {
        assertEquals("PLATTER · READY", PlatterWidgetUpdater.formatWidgetStatus(isPlaying = false, hasTrack = false))
        assertEquals("NOW SPINNING", PlatterWidgetUpdater.formatWidgetStatus(isPlaying = true, hasTrack = true))
        assertEquals("PLATTER · PAUSED", PlatterWidgetUpdater.formatWidgetStatus(isPlaying = false, hasTrack = true))

        // Every handcrafted theme resolves cleanly; light vs dark palettes differ sharply
        val mocha = PlatterWidgetUpdater.resolveWidgetColors(ThemeSource.CATPPUCCIN_MOCHA)
        val coffee = PlatterWidgetUpdater.resolveWidgetColors(ThemeSource.COFFEE_PAPER)
        val ash = PlatterWidgetUpdater.resolveWidgetColors(ThemeSource.ASH_MONO)
        assertNotEquals(mocha.bgArgb, coffee.bgArgb)
        assertNotEquals(mocha.accentArgb, ash.accentArgb)

        ThemeSource.entries.forEach { source ->
            val palette = PlatterWidgetUpdater.resolveWidgetColors(
                themeSource = source,
                darkMode = DarkModePreference.DARK
            )
            assertEquals(255, (palette.textArgb ushr 24) and 0xFF)
            assertEquals(255, (palette.accentArgb ushr 24) and 0xFF)
        }

        // All 4 transport icon masks must be exactly 16 rows × 16 columns
        PlatterWidgetUpdater.TransportIcon.entries.forEach { icon ->
            val mask = PlatterWidgetUpdater.transportIconMask(icon)
            assertEquals("Expected 16 rows for $icon", 16, mask.size)
            assertTrue("Expected 16 cols per row for $icon", mask.all { it.length == 16 })
        }
    }

    @Test
    fun versionAndWidgetManifestResources_areProperlyRegistered() {
        assertEquals("1.1.0", PlatterMeta.VERSION_NAME)

        val projectRoot = generateSequence(File(System.getProperty("user.dir") ?: ".")) { it.parentFile }
            .firstOrNull { File(it, "app/src/main/AndroidManifest.xml").exists() }
            ?: File("/home/solus/.gemini/antigravity/scratch/platter")

        val gradleText = File(projectRoot, "app/build.gradle.kts").readText()
        assertTrue(Regex("""versionCode\s*=\s*2""").containsMatchIn(gradleText))
        assertTrue(Regex("""versionName\s*=\s*"1\.1\.0"""").containsMatchIn(gradleText))

        val manifest = File(projectRoot, "app/src/main/AndroidManifest.xml").readText()
        assertTrue(manifest.contains("PlatterWidgetProvider"))
        assertTrue(manifest.contains("android.appwidget.action.APPWIDGET_UPDATE"))
        assertTrue(manifest.contains("dev.platter.vinyl.widget.ACTION_PLAY_PAUSE"))
        assertTrue(manifest.contains("dev.platter.vinyl.widget.ACTION_NEXT"))
        assertTrue(manifest.contains("dev.platter.vinyl.widget.ACTION_PREV"))
        assertTrue(manifest.contains("@xml/platter_widget_info"))

        val widgetLayout = File(projectRoot, "app/src/main/res/layout/widget_platter_turntable.xml")
        assertTrue(widgetLayout.exists())
        val layoutText = widgetLayout.readText()
        listOf(
            "widget_bg",
            "widget_root",
            "widget_vinyl_art",
            "widget_status",
            "widget_title",
            "widget_artist",
            "widget_btn_prev",
            "widget_btn_play_pause",
            "widget_btn_next"
        ).forEach { id ->
            assertTrue("Missing widget layout id $id", layoutText.contains("@+id/$id"))
        }

        val widgetDir = File(projectRoot, "app/src/main/java/dev/platter/vinyl/widget")
        assertTrue(widgetDir.exists())
        widgetDir.walkTopDown().filter { it.isFile && it.extension == "kt" }.forEach { file ->
            assertFalse(
                "Widget file ${file.name} must not contain remote http(s) URLs",
                Regex("""https?://""").containsMatchIn(file.readText())
            )
        }
    }
}
