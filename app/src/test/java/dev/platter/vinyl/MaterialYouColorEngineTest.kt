package dev.platter.vinyl

import androidx.compose.material3.ColorScheme
import dev.platter.vinyl.model.DemoCrateData
import dev.platter.vinyl.model.ThemeSource
import dev.platter.vinyl.ui.theme.contrastRatio
import dev.platter.vinyl.ui.theme.derivePlatterColorScheme
import dev.platter.vinyl.ui.theme.ghosttyColorScheme
import dev.platter.vinyl.ui.theme.themePreviewSwatches
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MaterialYouColorEngineTest {

    private fun assertWcagScheme(label: String, scheme: ColorScheme) {
        val pairs = listOf(
            "primary/onPrimary" to (scheme.onPrimary to scheme.primary),
            "surface/onSurface" to (scheme.onSurface to scheme.surface),
            "background/onBackground" to (scheme.onBackground to scheme.background),
            "primaryContainer/onPrimaryContainer" to (scheme.onPrimaryContainer to scheme.primaryContainer),
            "secondary/onSecondary" to (scheme.onSecondary to scheme.secondary),
            "tertiary/onTertiary" to (scheme.onTertiary to scheme.tertiary)
        )
        pairs.forEach { (pairName, colors) ->
            val ratio = contrastRatio(colors.first, colors.second)
            assertTrue(
                "$label -> $pairName contrast ratio %.2f is below WCAG AA 4.5:1".format(ratio),
                ratio >= 4.5
            )
        }
    }

    @Test
    fun derivePlatterColorScheme_extremeAndDemoSeeds_meetWcagAAInDarkAndLight() {
        val seedColors = listOf(
            "PureBlack" to 0xFF000000.toInt(),
            "NearBlack" to 0xFF0B0B0D.toInt(),
            "PureWhite" to 0xFFFFFFFF.toInt(),
            "BrightCream" to 0xFFFFF8E1.toInt(),
            "PureRed" to 0xFFFF0000.toInt(),
            "PureGreen" to 0xFF00FF00.toInt(),
            "PureBlue" to 0xFF0000FF.toInt(),
            "NeonYellow" to 0xFFFFFF00.toInt(),
            "NeonMagenta" to 0xFFFF00FF.toInt(),
            "NeonCyan" to 0xFF00FFFF.toInt(),
            "MidGray" to 0xFF808080.toInt(),
            "CharcoalGray" to 0xFF333333.toInt()
        ) + DemoCrateData.albums.mapNotNull { album ->
            album.vibrantColorArgb?.let { "Album(${album.title})" to it }
        }

        seedColors.forEach { (name, seed) ->
            assertWcagScheme("$name [Dark]", derivePlatterColorScheme(seed, isDark = true))
            assertWcagScheme("$name [Light]", derivePlatterColorScheme(seed, isDark = false))
        }
    }

    @Test
    fun handcraftedTerminalAndSignatureThemes_allFifteenMeetWcagAA_andHaveFourSwatches() {
        val fixedThemes = ThemeSource.entries.filter { it.forcedDark != null }
        assertEquals("Expected 15 handcrafted themes (13 Ghostty + Ash Mono + Coffee Paper)", 15, fixedThemes.size)
        assertTrue(ThemeSource.ASH_MONO in fixedThemes)
        assertTrue(ThemeSource.COFFEE_PAPER in fixedThemes)

        fixedThemes.forEach { source ->
            val scheme = ghosttyColorScheme(source)
            assertNotNull("Missing colorScheme for $source", scheme)
            assertWcagScheme("Theme(${source.displayName})", scheme!!)
        }

        ThemeSource.entries.forEach { source ->
            val swatches = themePreviewSwatches(source, 0xFFD97228.toInt())
            assertEquals("Expected 4 preview swatches for $source", 4, swatches.size)
        }
    }

    @Test
    fun contrastRatio_knownBlackWhiteEndpoints() {
        val ratio = contrastRatio(
            androidx.compose.ui.graphics.Color.White,
            androidx.compose.ui.graphics.Color.Black
        )
        assertTrue("Expected ~21:1, got $ratio", ratio in 20.9..21.1)

        val same = contrastRatio(
            androidx.compose.ui.graphics.Color.Gray,
            androidx.compose.ui.graphics.Color.Gray
        )
        assertTrue("Expected 1:1, got $same", same in 0.99..1.01)
    }
}
