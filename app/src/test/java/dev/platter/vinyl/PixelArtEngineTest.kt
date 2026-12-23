package dev.platter.vinyl

import dev.platter.vinyl.model.PixelStyle
import dev.platter.vinyl.ui.turntable.PixelArtEngine
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PixelArtEngineTest {

    @Test
    fun pixelStyleEnum_definesExpectedHiBitGridSizes() {
        assertEquals(64, PixelStyle.HI_BIT_64.gridSize)
        assertEquals(48, PixelStyle.CRISP_48.gridSize)
        assertEquals(96, PixelStyle.ULTRA_96.gridSize)
        assertEquals(0, PixelStyle.ORIGINAL_SMOOTH.gridSize)
    }

    @Test
    fun fallbackArtworkPixels_matchesRequestedDimensionsAndIsDeterministic() {
        for (grid in listOf(48, 64, 96)) {
            val first = PixelArtEngine.generateFallbackArtworkPixels(
                seed = -10L,
                title = "Amber Horizons",
                subtitle = "Harbor & Reed",
                primaryColorArgb = 0xFFD97228.toInt(),
                secondaryColorArgb = 0xFF7D3B12.toInt(),
                gridSize = grid,
                circularLabel = false
            )
            val second = PixelArtEngine.generateFallbackArtworkPixels(
                seed = -10L,
                title = "Amber Horizons",
                subtitle = "Harbor & Reed",
                primaryColorArgb = 0xFFD97228.toInt(),
                secondaryColorArgb = 0xFF7D3B12.toInt(),
                gridSize = grid,
                circularLabel = false
            )

            assertEquals(grid * grid, first.size)
            assertArrayEquals("Fallback pixel art must be deterministic for seed/title", first, second)
            // Square cover must be fully opaque and use a rich multi-color pixel palette
            assertTrue(first.all { ((it ushr 24) and 0xFF) == 255 })
            assertTrue("Expected rich hi-bit palette (>= 12 colors)", first.toSet().size >= 12)
        }
    }

    @Test
    fun fallbackArtworkPixels_circularLabelMasksCornersTransparent() {
        val grid = 64
        val pixels = PixelArtEngine.generateFallbackArtworkPixels(
            seed = -20L,
            title = "Midnight Pressing",
            subtitle = "Nora Halvorsen Quartet",
            primaryColorArgb = 0xFF4A78D0.toInt(),
            secondaryColorArgb = 0xFF17274D.toInt(),
            gridSize = grid,
            circularLabel = true,
            rpmLabel = "33"
        )

        assertEquals(grid * grid, pixels.size)
        // All 4 corners lie outside the label circle and must be transparent
        assertEquals(0, (pixels[0] ushr 24) and 0xFF)
        assertEquals(0, (pixels[grid - 1] ushr 24) and 0xFF)
        assertEquals(0, (pixels[(grid - 1) * grid] ushr 24) and 0xFF)
        assertEquals(0, (pixels[grid * grid - 1] ushr 24) and 0xFF)

        // Pixels well inside the label (avoiding exact center spindle hole) must be opaque
        val ringSample = pixels[(grid / 2) * grid + (grid / 4)]
        assertEquals(255, (ringSample ushr 24) and 0xFF)
    }

    @Test
    fun fallbackArtworkPixels_differsAcrossAlbums() {
        val amber = PixelArtEngine.generateFallbackArtworkPixels(
            seed = -10L,
            title = "Amber Horizons",
            subtitle = "Harbor & Reed",
            primaryColorArgb = 0xFFD97228.toInt(),
            secondaryColorArgb = 0xFF7D3B12.toInt(),
            gridSize = 48
        )
        val cobalt = PixelArtEngine.generateFallbackArtworkPixels(
            seed = -20L,
            title = "Midnight Pressing",
            subtitle = "Nora Halvorsen",
            primaryColorArgb = 0xFF4A78D0.toInt(),
            secondaryColorArgb = 0xFF17274D.toInt(),
            gridSize = 48
        )
        assertFalse(amber.contentEquals(cobalt))
    }
}
