package dev.platter.vinyl.ui.turntable

import android.graphics.Bitmap
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import dev.platter.vinyl.model.PlinthStyle
import dev.platter.vinyl.model.VinylMaterial
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * High-Bit (32-bit HD) Pixel Art rendering engine for Platter.
 *
 * Generates ultra-crisp, nearest-neighbor-ready pixel art buffers (`FilterQuality.None`)
 * featuring 4x4 ordered Bayer dithering, concentric vinyl micro-grooves, splatter/marble wax,
 * machined plinth textures, corner screws, strobe speed dots, pixelized album-art labels,
 * handcrafted no-artwork geometric pressing labels, and an S-curved audiophile tonearm.
 */
object PixelArtEngine {

    private const val MAX_CACHE_BYTES: Int = 24 * 1024 * 1024 // 24 MB LRU budget
    private val cacheLock = Any()
    private var currentCacheBytes = 0
    private val bitmapCache = object : LinkedHashMap<String, ImageBitmap>(64, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, ImageBitmap>?): Boolean {
            return false // Managed explicitly by byte budget below
        }
    }

    private fun byteSizeOf(bitmap: ImageBitmap): Int =
        (bitmap.width * bitmap.height * 4).coerceAtLeast(1)

    /** Returns a cached [ImageBitmap] synchronously (instant O(1) hit for UI thread scrolling). */
    fun getCached(key: String): ImageBitmap? = synchronized(cacheLock) {
        bitmapCache[key]
    }

    /** Stores an [ImageBitmap] in the LRU cache, evicting eldest entries past [MAX_CACHE_BYTES]. */
    fun putCached(key: String, bitmap: ImageBitmap) {
        val entryBytes = byteSizeOf(bitmap)
        if (entryBytes > MAX_CACHE_BYTES / 2) return
        synchronized(cacheLock) {
            val previous = bitmapCache.put(key, bitmap)
            if (previous != null) {
                currentCacheBytes -= byteSizeOf(previous)
            }
            currentCacheBytes += entryBytes
            val it = bitmapCache.entries.iterator()
            while (currentCacheBytes > MAX_CACHE_BYTES && it.hasNext()) {
                val eldest = it.next()
                currentCacheBytes -= byteSizeOf(eldest.value)
                it.remove()
            }
        }
    }

    /** Clears all cached pixel-art bitmaps (useful on low-memory callbacks or tests). */
    fun clearCache() = synchronized(cacheLock) {
        bitmapCache.clear()
        currentCacheBytes = 0
    }

    /** Current number of cached entries (for diagnostics & unit tests). */
    fun cacheEntryCount(): Int = synchronized(cacheLock) { bitmapCache.size }

    fun pixelizeBitmapCached(
        cacheKey: String,
        source: Bitmap,
        gridSize: Int = 72,
        paletteDither: Boolean = true,
        levelsPerChannel: Int = 14,
        circularMask: Boolean = false
    ): ImageBitmap {
        getCached(cacheKey)?.let { return it }
        val created = pixelizeBitmap(
            source = source,
            gridSize = gridSize,
            paletteDither = paletteDither,
            levelsPerChannel = levelsPerChannel,
            circularMask = circularMask
        )
        putCached(cacheKey, created)
        return created
    }

    fun getOrGenerateFallbackArtworkBitmap(
        seed: Long,
        title: String,
        subtitle: String,
        primaryColorArgb: Int,
        secondaryColorArgb: Int,
        gridSize: Int = 72,
        circularLabel: Boolean = false,
        rpmLabel: String? = null
    ): ImageBitmap {
        val key = "fb|$seed|$title|$subtitle|$primaryColorArgb|$secondaryColorArgb|$gridSize|$circularLabel|${rpmLabel.orEmpty()}"
        getCached(key)?.let { return it }
        return generateFallbackArtworkBitmap(
            seed = seed,
            title = title,
            subtitle = subtitle,
            primaryColorArgb = primaryColorArgb,
            secondaryColorArgb = secondaryColorArgb,
            gridSize = gridSize,
            circularLabel = circularLabel,
            rpmLabel = rpmLabel
        ).also { putCached(key, it) }
    }

    fun fallbackArtworkCacheKey(
        seed: Long,
        title: String,
        subtitle: String,
        primaryColorArgb: Int,
        secondaryColorArgb: Int,
        gridSize: Int,
        circularLabel: Boolean,
        rpmLabel: String?
    ): String = "fb|$seed|$title|$subtitle|$primaryColorArgb|$secondaryColorArgb|$gridSize|$circularLabel|${rpmLabel.orEmpty()}"

    fun vinylDiscCacheKey(
        material: VinylMaterial,
        primaryColorArgb: Int,
        tertiaryColorArgb: Int,
        seed: Long,
        showStrobeDots: Boolean,
        strobeDotArgb: Int,
        gridSize: Int
    ): String = "disc|${material.name}|$primaryColorArgb|$tertiaryColorArgb|$seed|$showStrobeDots|$strobeDotArgb|$gridSize"

    fun getOrGenerateVinylDiscBitmap(
        material: VinylMaterial,
        primaryColorArgb: Int,
        tertiaryColorArgb: Int,
        seed: Long,
        showStrobeDots: Boolean,
        strobeDotArgb: Int,
        gridSize: Int = 208
    ): ImageBitmap {
        val key = vinylDiscCacheKey(material, primaryColorArgb, tertiaryColorArgb, seed, showStrobeDots, strobeDotArgb, gridSize)
        getCached(key)?.let { return it }
        return generateVinylDiscBitmap(
            material = material,
            primaryColorArgb = primaryColorArgb,
            tertiaryColorArgb = tertiaryColorArgb,
            seed = seed,
            showStrobeDots = showStrobeDots,
            strobeDotArgb = strobeDotArgb,
            gridSize = gridSize
        ).also { putCached(key, it) }
    }

    fun getOrGenerateVinylSheenOverlayBitmap(
        isDark: Boolean,
        material: VinylMaterial,
        primaryColorArgb: Int,
        brassAccentArgb: Int,
        gridSize: Int = 208
    ): ImageBitmap {
        val key = "sheen|$isDark|${material.name}|$primaryColorArgb|$brassAccentArgb|$gridSize"
        getCached(key)?.let { return it }
        return generateVinylSheenOverlayBitmap(
            isDark = isDark,
            material = material,
            primaryColorArgb = primaryColorArgb,
            brassAccentArgb = brassAccentArgb,
            gridSize = gridSize
        ).also { putCached(key, it) }
    }

    fun getOrGeneratePlinthBitmap(
        style: PlinthStyle,
        surfaceColorArgb: Int,
        bevelColorArgb: Int,
        accentColorArgb: Int,
        isDark: Boolean,
        gridSize: Int = 224
    ): ImageBitmap {
        val key = "plinth|${style.name}|$surfaceColorArgb|$bevelColorArgb|$accentColorArgb|$isDark|$gridSize"
        getCached(key)?.let { return it }
        return generatePlinthBitmap(
            style = style,
            surfaceColorArgb = surfaceColorArgb,
            bevelColorArgb = bevelColorArgb,
            accentColorArgb = accentColorArgb,
            isDark = isDark,
            gridSize = gridSize
        ).also { putCached(key, it) }
    }

    fun getOrGenerateTonearmBitmap(
        armProgressAngleDeg: Float,
        isPlaying: Boolean,
        isNeedleDropped: Boolean,
        accentLedArgb: Int,
        brassAccentArgb: Int,
        gridSize: Int = 224
    ): ImageBitmap {
        val key = "arm|$armProgressAngleDeg|$isPlaying|$isNeedleDropped|$accentLedArgb|$brassAccentArgb|$gridSize"
        getCached(key)?.let { return it }
        return generateTonearmBitmap(
            armProgressAngleDeg = armProgressAngleDeg,
            isPlaying = isPlaying,
            isNeedleDropped = isNeedleDropped,
            accentLedArgb = accentLedArgb,
            brassAccentArgb = brassAccentArgb,
            gridSize = gridSize
        ).also { putCached(key, it) }
    }

    fun getOrGenerateMiniVinylDiscBitmap(
        material: VinylMaterial,
        primaryColorArgb: Int,
        tertiaryColorArgb: Int,
        seed: Long,
        gridSize: Int = 56
    ): ImageBitmap {
        val key = "mini|${material.name}|$primaryColorArgb|$tertiaryColorArgb|$seed|$gridSize"
        getCached(key)?.let { return it }
        return generateMiniVinylDiscBitmap(
            material = material,
            primaryColorArgb = primaryColorArgb,
            tertiaryColorArgb = tertiaryColorArgb,
            seed = seed,
            gridSize = gridSize
        ).also { putCached(key, it) }
    }

    /** 4x4 Ordered Bayer threshold matrix normalized to `[0, 15]`. */
    private val BAYER_4X4 = intArrayOf(
        0, 8, 2, 10,
        12, 4, 14, 6,
        3, 11, 1, 9,
        15, 7, 13, 5
    )

    /** Returns a centered threshold offset in `[-0.5, +0.5]` for crisp ordered dithering. */
    private fun bayerOffset(x: Int, y: Int): Float {
        val idx = ((y and 3) shl 2) or (x and 3)
        return (BAYER_4X4[idx] + 0.5f) / 16f - 0.5f
    }

    /** Ultra-crisp 3x5 bitmap glyphs for authentic micro-print on pixel vinyl labels. */
    private val GLYPHS_3X5: Map<Char, IntArray> = mapOf(
        '0' to intArrayOf(0b111, 0b101, 0b101, 0b101, 0b111),
        '1' to intArrayOf(0b010, 0b110, 0b010, 0b010, 0b111),
        '2' to intArrayOf(0b111, 0b001, 0b111, 0b100, 0b111),
        '3' to intArrayOf(0b111, 0b001, 0b111, 0b001, 0b111),
        '4' to intArrayOf(0b101, 0b101, 0b111, 0b001, 0b001),
        '5' to intArrayOf(0b111, 0b100, 0b111, 0b001, 0b111),
        '6' to intArrayOf(0b111, 0b100, 0b111, 0b101, 0b111),
        '7' to intArrayOf(0b111, 0b001, 0b010, 0b010, 0b010),
        '8' to intArrayOf(0b111, 0b101, 0b111, 0b101, 0b111),
        '9' to intArrayOf(0b111, 0b101, 0b111, 0b001, 0b111),
        'A' to intArrayOf(0b010, 0b101, 0b111, 0b101, 0b101),
        'B' to intArrayOf(0b110, 0b101, 0b110, 0b101, 0b110),
        'C' to intArrayOf(0b111, 0b100, 0b100, 0b100, 0b111),
        'D' to intArrayOf(0b110, 0b101, 0b101, 0b101, 0b110),
        'E' to intArrayOf(0b111, 0b100, 0b110, 0b100, 0b111),
        'F' to intArrayOf(0b111, 0b100, 0b110, 0b100, 0b100),
        'G' to intArrayOf(0b111, 0b100, 0b101, 0b101, 0b111),
        'H' to intArrayOf(0b101, 0b101, 0b111, 0b101, 0b101),
        'I' to intArrayOf(0b111, 0b010, 0b010, 0b010, 0b111),
        'J' to intArrayOf(0b001, 0b001, 0b001, 0b101, 0b111),
        'K' to intArrayOf(0b101, 0b101, 0b110, 0b101, 0b101),
        'L' to intArrayOf(0b100, 0b100, 0b100, 0b100, 0b111),
        'M' to intArrayOf(0b101, 0b111, 0b111, 0b101, 0b101),
        'N' to intArrayOf(0b111, 0b101, 0b101, 0b101, 0b101),
        'O' to intArrayOf(0b111, 0b101, 0b101, 0b101, 0b111),
        'P' to intArrayOf(0b111, 0b101, 0b111, 0b100, 0b100),
        'Q' to intArrayOf(0b111, 0b101, 0b101, 0b111, 0b001),
        'R' to intArrayOf(0b110, 0b101, 0b110, 0b101, 0b101),
        'S' to intArrayOf(0b111, 0b100, 0b111, 0b001, 0b111),
        'T' to intArrayOf(0b111, 0b010, 0b010, 0b010, 0b010),
        'U' to intArrayOf(0b101, 0b101, 0b101, 0b101, 0b111),
        'V' to intArrayOf(0b101, 0b101, 0b101, 0b101, 0b010),
        'W' to intArrayOf(0b101, 0b101, 0b111, 0b111, 0b101),
        'X' to intArrayOf(0b101, 0b101, 0b010, 0b101, 0b101),
        'Y' to intArrayOf(0b101, 0b101, 0b010, 0b010, 0b010),
        'Z' to intArrayOf(0b111, 0b001, 0b010, 0b100, 0b111),
        '-' to intArrayOf(0b000, 0b000, 0b111, 0b000, 0b000),
        '.' to intArrayOf(0b000, 0b000, 0b000, 0b000, 0b010),
        '/' to intArrayOf(0b001, 0b001, 0b010, 0b100, 0b100),
        '&' to intArrayOf(0b010, 0b101, 0b010, 0b101, 0b011)
    )

    private fun packArgb(a: Int, r: Int, g: Int, b: Int): Int =
        ((a and 0xFF) shl 24) or ((r and 0xFF) shl 16) or ((g and 0xFF) shl 8) or (b and 0xFF)

    private fun blendArgb(dst: Int, src: Int): Int {
        val sa = (src ushr 24) and 0xFF
        if (sa == 0) return dst
        if (sa == 255) return src
        val da = (dst ushr 24) and 0xFF
        val inv = 255 - sa
        val outA = sa + (da * inv) / 255
        if (outA == 0) return 0
        val sr = (src ushr 16) and 0xFF
        val sg = (src ushr 8) and 0xFF
        val sb = src and 0xFF
        val dr = (dst ushr 16) and 0xFF
        val dg = (dst ushr 8) and 0xFF
        val db = dst and 0xFF
        val r = (sr * sa + dr * da * inv / 255) / outA
        val g = (sg * sa + dg * da * inv / 255) / outA
        val b = (sb * sa + db * da * inv / 255) / outA
        return packArgb(outA, r, g, b)
    }

    private fun lerpColor(a: Int, b: Int, t: Float): Int {
        val ct = t.coerceIn(0f, 1f)
        val aa = (a ushr 24) and 0xFF
        val ar = (a ushr 16) and 0xFF
        val ag = (a ushr 8) and 0xFF
        val ab = a and 0xFF
        val ba = (b ushr 24) and 0xFF
        val br = (b ushr 16) and 0xFF
        val bg = (b ushr 8) and 0xFF
        val bb = b and 0xFF
        return packArgb(
            (aa + (ba - aa) * ct).roundToInt(),
            (ar + (br - ar) * ct).roundToInt(),
            (ag + (bg - ag) * ct).roundToInt(),
            (ab + (bb - ab) * ct).roundToInt()
        )
    }

    private fun scaleBrightness(argb: Int, factor: Float, alphaOverride: Int? = null): Int {
        val a = alphaOverride ?: ((argb ushr 24) and 0xFF)
        val r = (((argb ushr 16) and 0xFF) * factor).roundToInt().coerceIn(0, 255)
        val g = (((argb ushr 8) and 0xFF) * factor).roundToInt().coerceIn(0, 255)
        val b = ((argb and 0xFF) * factor).roundToInt().coerceIn(0, 255)
        return packArgb(a, r, g, b)
    }

    private fun withAlpha(argb: Int, alpha: Int): Int =
        ((alpha.coerceIn(0, 255)) shl 24) or (argb and 0x00FFFFFF)

    private fun hash2(a: Int, b: Int): Float {
        var n = a * 374761393 + b * 668265263
        n = (n xor (n ushr 13)) * 1274126177
        return ((n xor (n ushr 16)) and 0x7FFF) / 32767f
    }

    private fun valueNoise(x: Float, y: Float, seed: Int): Float {
        val xi = floor(x).toInt()
        val yi = floor(y).toInt()
        val xf = x - xi
        val yf = y - yi
        val u = xf * xf * (3f - 2f * xf)
        val v = yf * yf * (3f - 2f * yf)
        val n00 = hash2(xi + seed, yi)
        val n10 = hash2(xi + 1 + seed, yi)
        val n01 = hash2(xi + seed, yi + 1)
        val n11 = hash2(xi + 1 + seed, yi + 1)
        val nx0 = n00 + (n10 - n00) * u
        val nx1 = n01 + (n11 - n01) * u
        return nx0 + (nx1 - nx0) * v
    }

    private fun quantizeChannel(value: Int, levels: Int, dither: Float): Int {
        val step = 255f / (levels - 1).coerceAtLeast(1)
        val biased = (value + dither * step * 0.72f).coerceIn(0f, 255f)
        return ((biased / step).roundToInt() * step).roundToInt().coerceIn(0, 255)
    }

    private fun drawPixelText(
        pixels: IntArray,
        size: Int,
        text: String,
        centerX: Int,
        topY: Int,
        colorArgb: Int,
        scale: Int = 1,
        circularClipRadiusSq: Float? = null,
        clipCx: Float = size / 2f,
        clipCy: Float = size / 2f
    ) {
        val upper = text.uppercase()
        if (upper.isEmpty()) return
        val charW = 3 * scale
        val gap = scale
        val totalW = upper.length * charW + (upper.length - 1) * gap
        var cursorX = centerX - totalW / 2
        for (ch in upper) {
            val glyph = GLYPHS_3X5[ch]
            if (glyph != null) {
                for (row in 0 until 5) {
                    val bits = glyph[row]
                    for (col in 0 until 3) {
                        if ((bits and (1 shl (2 - col))) != 0) {
                            for (sy in 0 until scale) {
                                for (sx in 0 until scale) {
                                    val px = cursorX + col * scale + sx
                                    val py = topY + row * scale + sy
                                    if (px in 0 until size && py in 0 until size) {
                                        if (circularClipRadiusSq == null ||
                                            ((px + 0.5f - clipCx) * (px + 0.5f - clipCx) +
                                                (py + 0.5f - clipCy) * (py + 0.5f - clipCy) <= circularClipRadiusSq)
                                        ) {
                                            pixels[py * size + px] = blendArgb(pixels[py * size + px], colorArgb)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
            cursorX += charW + gap
        }
    }

    private fun toImageBitmap(pixels: IntArray, width: Int, height: Int): ImageBitmap {
        val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        bmp.setPixels(pixels, 0, width, 0, 0, width, height)
        return bmp.asImageBitmap()
    }

    /**
     * Converts any loaded album artwork [Bitmap] into museum-grade high-bit (32-bit HD)
     * pixel art using center-crop box scaling, micro-contrast refinement, optional 4x4
     * Bayer ordered dithering, and gentle tonal quantization.
     */
    fun pixelizeBitmap(
        source: Bitmap,
        gridSize: Int = 72,
        paletteDither: Boolean = true,
        levelsPerChannel: Int = 14,
        circularMask: Boolean = false
    ): ImageBitmap {
        val target = gridSize.coerceIn(16, 256)
        val sw = source.width.coerceAtLeast(1)
        val sh = source.height.coerceAtLeast(1)
        val cropSide = min(sw, sh)
        val offsetX = (sw - cropSide) / 2
        val offsetY = (sh - cropSide) / 2

        val cropped = if (offsetX != 0 || offsetY != 0) {
            Bitmap.createBitmap(source, offsetX, offsetY, cropSide, cropSide)
        } else {
            source
        }
        val scaled = Bitmap.createScaledBitmap(cropped, target, target, true)
        val pixels = IntArray(target * target)
        scaled.getPixels(pixels, 0, target, 0, 0, target, target)

        val center = target / 2f
        val maxR = center - 0.5f

        for (y in 0 until target) {
            for (x in 0 until target) {
                val i = y * target + x
                if (circularMask) {
                    val dist = hypot(x + 0.5f - center, y + 0.5f - center)
                    if (dist > maxR) {
                        pixels[i] = 0
                        continue
                    }
                }
                val c = pixels[i]
                var r = (c ushr 16) and 0xFF
                var g = (c ushr 8) and 0xFF
                var b = c and 0xFF

                // Subtle rich saturation / contrast lift so pixel art pops warmly.
                val lum = (r * 0.299f + g * 0.587f + b * 0.114f)
                r = (lum + (r - lum) * 1.12f).roundToInt().coerceIn(0, 255)
                g = (lum + (g - lum) * 1.12f).roundToInt().coerceIn(0, 255)
                b = (lum + (b - lum) * 1.12f).roundToInt().coerceIn(0, 255)

                if (paletteDither) {
                    val dither = bayerOffset(x, y)
                    r = quantizeChannel(r, levelsPerChannel, dither)
                    g = quantizeChannel(g, levelsPerChannel, dither)
                    b = quantizeChannel(b, levelsPerChannel, dither)
                }
                pixels[i] = packArgb(255, r, g, b)
            }
        }

        if (scaled !== cropped) scaled.recycle()
        if (cropped !== source) cropped.recycle()

        return toImageBitmap(pixels, target, target)
    }

    /**
     * Generates a bespoke deterministic high-bit pixel art album sleeve / vinyl label
     * for tracks without artwork yet (inspired by Blue Note × Teenage Engineering × hi-bit pixel art).
     */
    fun generateFallbackArtworkPixels(
        seed: Long,
        title: String,
        subtitle: String,
        primaryColorArgb: Int,
        secondaryColorArgb: Int,
        gridSize: Int = 72,
        circularLabel: Boolean = false,
        rpmLabel: String? = null
    ): IntArray {
        val pixels = IntArray(gridSize * gridSize)
        val cx = gridSize / 2f
        val cy = gridSize / 2f
        val maxR = cx - 0.5f

        val baseDark = lerpColor(0xFF141214.toInt(), primaryColorArgb, 0.28f)
        val creamPaper = lerpColor(0xFFF6EFE2.toInt(), primaryColorArgb, 0.08f)
        val midTone = lerpColor(primaryColorArgb, secondaryColorArgb, 0.42f)
        val accentBright = lerpColor(primaryColorArgb, 0xFFFFF5DC.toInt(), 0.34f)
        val variant = abs(seed.toInt() xor title.hashCode()) % 5
        val noiseSeed = (seed.toInt() * 31) xor title.hashCode()

        for (y in 0 until gridSize) {
            for (x in 0 until gridSize) {
                val nx = (x + 0.5f) / gridSize
                val ny = (y + 0.5f) / gridSize
                val dx = x + 0.5f - cx
                val dy = y + 0.5f - cy
                val dist = hypot(dx, dy)
                if (circularLabel && dist > maxR) continue

                val d = bayerOffset(x, y)

                val color = when (variant) {
                    // 0: Horizon Sun & Retro Vinyl Ridges
                    0 -> {
                        val sunDist = hypot((nx - 0.5f) * 1.15f, (ny - 0.46f) * 1.15f)
                        when {
                            ny < 0.58f && sunDist < 0.27f -> {
                                val stripe = ((ny * 26f).toInt() % 3 == 0 && ny > 0.36f)
                                if (stripe) lerpColor(accentBright, baseDark, 0.16f)
                                else lerpColor(accentBright, secondaryColorArgb, ((ny - 0.22f) * 1.7f + d * 0.22f).coerceIn(0f, 1f))
                            }
                            ny >= 0.58f -> {
                                val wave = sin((nx * 14f + ny * 24f) + noiseSeed * 0.1f) * 0.04f
                                val band = ((ny - 0.58f + wave) * 18f + d * 0.4f).toInt()
                                if (band % 2 == 0) lerpColor(baseDark, primaryColorArgb, 0.35f)
                                else baseDark
                            }
                            else -> lerpColor(baseDark, midTone, (ny * 0.95f + d * 0.18f).coerceIn(0f, 1f))
                        }
                    }
                    // 1: Modernist Diagonal Press Stripes (Blue Note inspired)
                    1 -> {
                        val diag = nx * 0.72f + ny * 0.68f + d * 0.03f
                        val ridge = sin(dist * 0.72f) * 0.025f
                        when {
                            diag < 0.38f -> baseDark
                            diag < 0.46f + ridge -> accentBright
                            diag < 0.64f -> lerpColor(primaryColorArgb, baseDark, 0.18f)
                            diag < 0.71f -> creamPaper
                            diag < 0.84f -> lerpColor(secondaryColorArgb, primaryColorArgb, 0.35f)
                            else -> baseDark
                        }
                    }
                    // 2: Soundwave Equalizer Blocks
                    2 -> {
                        val col = (nx * 12f).toInt()
                        val colCenter = abs(col - 5.5f) / 6f
                        val barH = (0.16f + (1f - colCenter) * 0.32f + hash2(col, noiseSeed) * 0.24f)
                        val distFromMid = abs(ny - 0.52f)
                        val rowCell = (ny * 28f).toInt()
                        when {
                            distFromMid < barH && (rowCell % 2 == 0 || distFromMid < barH * 0.45f) -> {
                                lerpColor(accentBright, secondaryColorArgb, (distFromMid / barH + d * 0.25f).coerceIn(0f, 1f))
                            }
                            else -> lerpColor(baseDark, midTone, (ny * 0.5f + d * 0.14f).coerceIn(0f, 1f))
                        }
                    }
                    // 3: Concentric Botanical / Ripple Pressing
                    3 -> {
                        val wave = sin(nx * 9f + noiseSeed) * 0.05f + cos(ny * 8f) * 0.04f
                        val rNorm = (dist / maxR) + wave
                        val ring = (rNorm * 8.5f + d * 0.32f).toInt()
                        when (ring % 4) {
                            0 -> accentBright
                            1 -> lerpColor(primaryColorArgb, baseDark, 0.15f)
                            2 -> lerpColor(creamPaper, secondaryColorArgb, 0.32f)
                            else -> baseDark
                        }
                    }
                    // 4: Swiss Geometric Grid & Monolith
                    else -> {
                        val gx = nx - 0.5f
                        val gy = ny - 0.5f
                        val diamond = abs(gx) + abs(gy)
                        when {
                            diamond < 0.24f -> accentBright
                            diamond < 0.28f -> creamPaper
                            (gx > 0f && gy > 0f) -> lerpColor(secondaryColorArgb, baseDark, 0.35f)
                            (gx < 0f && gy < 0f) -> lerpColor(primaryColorArgb, baseDark, 0.22f)
                            else -> {
                                val check = (((x / 4) + (y / 4)) and 1) == 0
                                if (check) baseDark else lerpColor(baseDark, primaryColorArgb, 0.36f)
                            }
                        }
                    }
                }

                // Subtle fine paper/vinyl pixel grain
                val grain = (hash2(x, y + noiseSeed) - 0.5f) * 0.08f
                val tinted = scaleBrightness(color, 1f + grain)

                // Crisp circular pressing framing if generating a center label
                var out = tinted
                if (circularLabel) {
                    val rRatio = dist / maxR
                    // Top cream pressing banner stripe for authentic LP paper label look
                    if (rRatio in 0.89f..1.0f) {
                        out = if (dy < 0) scaleBrightness(creamPaper, 0.96f) else scaleBrightness(creamPaper, 0.80f)
                    } else if (rRatio in 0.83f..0.89f) {
                        out = lerpColor(baseDark, primaryColorArgb, 0.25f)
                    } else if (rRatio in 0.20f..0.24f) {
                        out = scaleBrightness(out, 0.72f)
                    }
                }
                pixels[y * gridSize + x] = out
            }
        }

        // Stamp crisp micro-print ONLY on circular vinyl center labels where real LP labels carry text;
        // square album sleeves stay pure, uncluttered Blue Note × TE geometric pixel art!
        if (circularLabel) {
            val inkColor = 0xFFFFFFFF.toInt()
            val shadowColor = withAlpha(0xFF000000.toInt(), 150)
            val clipSq = maxR * maxR
            val topText = rpmLabel ?: "PLTR"
            drawPixelText(pixels, gridSize, topText, gridSize / 2, (gridSize * 0.20f).toInt() + 1, shadowColor, 1, clipSq, cx, cy)
            drawPixelText(pixels, gridSize, topText, gridSize / 2, (gridSize * 0.20f).toInt(), inkColor, 1, clipSq, cx, cy)
            drawPixelText(pixels, gridSize, "SIDE A", gridSize / 2, (gridSize * 0.73f).toInt() + 1, shadowColor, 1, clipSq, cx, cy)
            drawPixelText(pixels, gridSize, "SIDE A", gridSize / 2, (gridSize * 0.73f).toInt(), inkColor, 1, clipSq, cx, cy)
        }

        return pixels
    }

    /** Generates a crisp [ImageBitmap] fallback cover sleeve or center label. */
    fun generateFallbackArtworkBitmap(
        seed: Long,
        title: String,
        subtitle: String,
        primaryColorArgb: Int,
        secondaryColorArgb: Int,
        gridSize: Int = 72,
        circularLabel: Boolean = false,
        rpmLabel: String? = null
    ): ImageBitmap {
        val pixels = generateFallbackArtworkPixels(
            seed = seed,
            title = title,
            subtitle = subtitle,
            primaryColorArgb = primaryColorArgb,
            secondaryColorArgb = secondaryColorArgb,
            gridSize = gridSize,
            circularLabel = circularLabel,
            rpmLabel = rpmLabel
        )
        return toImageBitmap(pixels, gridSize, gridSize)
    }

    /**
     * Renders the **rotating** high-bit pixel vinyl disc (machined strobe rim lip, vinyl material
     * pressing, concentric micro-grooves, dead-wax track separators, splatter/marble veins, and
     * inner paper-label mounting recess). Specular studio lighting is rendered separately so it
     * remains physically stationary while the disc spins at 60/120fps!
     */
    fun generateVinylDiscBitmap(
        material: VinylMaterial,
        primaryColorArgb: Int,
        tertiaryColorArgb: Int,
        seed: Long,
        showStrobeDots: Boolean,
        strobeDotArgb: Int,
        gridSize: Int = 208
    ): ImageBitmap {
        val pixels = IntArray(gridSize * gridSize)
        val cx = gridSize / 2f
        val cy = gridSize / 2f
        val outerR = cx - 2f
        val platterRimInnerR = outerR * 0.945f
        val grooveOuterR = outerR * 0.925f
        val grooveInnerR = outerR * 0.395f
        val deadWaxOuterR = outerR * 0.435f
        val labelR = outerR * 0.365f

        val noiseSeed = (seed.toInt() * 17) xor 0x5A3F

        // Precompute deterministic splatter rays for ALBUM_SPLATTER pressing.
        val splatterCount = 18
        val splatterAngles = FloatArray(splatterCount) { idx ->
            hash2(idx * 13, noiseSeed) * (2f * PI.toFloat())
        }
        val splatterWidths = FloatArray(splatterCount) { idx ->
            0.04f + hash2(idx * 29, noiseSeed + 7) * 0.09f
        }
        val splatterLengths = FloatArray(splatterCount) { idx ->
            0.50f + hash2(idx * 41, noiseSeed + 19) * 0.46f
        }
        val splatterIsTertiary = BooleanArray(splatterCount) { idx ->
            (idx % 3 == 0)
        }

        // Subtle track-band dead-wax dividers simulating a real LP side (4-5 songs).
        val trackBand1 = 0.78f
        val trackBand2 = 0.65f
        val trackBand3 = 0.53f

        for (y in 0 until gridSize) {
            for (x in 0 until gridSize) {
                val dx = x + 0.5f - cx
                val dy = y + 0.5f - cy
                val r = hypot(dx, dy)
                if (r > outerR) continue

                val angle = atan2(dy.toDouble(), dx.toDouble()).toFloat()
                val d = bayerOffset(x, y)
                val normR = r / outerR

                val out: Int = when {
                    // Outer machined aluminum / brass platter strobe bevel
                    r >= platterRimInnerR -> {
                        val rimPos = (r - platterRimInnerR) / (outerR - platterRimInnerR)
                        var bevel = if (rimPos > 0.72f) 0xFF3E424A.toInt()
                        else if (rimPos < 0.16f) 0xFF17191D.toInt()
                        else lerpColor(0xFF282B31.toInt(), 0xFF5D626C.toInt(), (0.5f + 0.5f * cos(angle + 0.7f) + d * 0.18f).coerceIn(0f, 1f))

                        if (showStrobeDots && rimPos in 0.25f..0.72f) {
                            val angleNorm = ((angle + PI.toFloat()) / (2f * PI.toFloat())) * 36f
                            val slot = angleNorm - floor(angleNorm)
                            if (slot in 0.34f..0.66f) {
                                // Two-row classic SL-1200 strobe dot pattern
                                if (rimPos in 0.34f..0.52f) {
                                    bevel = lerpColor(strobeDotArgb, 0xFFFFF2D6.toInt(), 0.22f)
                                } else if (rimPos in 0.56f..0.68f && (floor(angleNorm).toInt() and 1) == 0) {
                                    bevel = scaleBrightness(strobeDotArgb, 0.65f)
                                }
                            }
                        }
                        bevel
                    }

                    // Thin dark rim shadow lip around vinyl edge
                    r >= grooveOuterR -> {
                        val edgeLight = 0.72f + 0.36f * cos(angle + 0.9f)
                        scaleBrightness(vinylBaseColor(material, primaryColorArgb), edgeLight * 0.65f)
                    }

                    // Grooved vinyl playing zone + smooth runout dead wax
                    r >= labelR -> {
                        val baseColor = computeMaterialVinylPixel(
                            material = material,
                            rNorm = normR,
                            angle = angle,
                            dx = dx,
                            dy = dy,
                            dither = d,
                            primaryColorArgb = primaryColorArgb,
                            tertiaryColorArgb = tertiaryColorArgb,
                            noiseSeed = noiseSeed,
                            splatterAngles = splatterAngles,
                            splatterWidths = splatterWidths,
                            splatterLengths = splatterLengths,
                            splatterIsTertiary = splatterIsTertiary
                        )

                        val isDeadWax = r < deadWaxOuterR ||
                            abs(normR - trackBand1) < 0.008f ||
                            abs(normR - trackBand2) < 0.008f ||
                            abs(normR - trackBand3) < 0.008f

                        if (isDeadWax) {
                            // Mirror-smooth dark dead-wax separator rings
                            scaleBrightness(baseColor, 0.80f + d * 0.06f)
                        } else {
                            // Crisp high-bit concentric pixel micro-grooves
                            val groovePhase = r * 1.48f
                            val wave = sin(groovePhase * PI.toFloat() * 2f)
                            val microNoise = (hash2(r.toInt(), (angle * 8f).toInt() + noiseSeed) - 0.5f) * 0.07f
                            val grooveShade = 1.0f + (wave * 0.14f) + microNoise + (d * 0.08f)
                            var gCol = scaleBrightness(baseColor, grooveShade)

                            // Runout spiral accent glint right near dead-wax edge
                            if (r in grooveInnerR..(deadWaxOuterR + 1.5f)) {
                                gCol = scaleBrightness(gCol, 1.08f)
                            }
                            gCol
                        }
                    }

                    // Inner center label base ring (actual pixelized artwork is overlaid in compose/bitmap)
                    else -> {
                        val labelEdge = (labelR - r)
                        if (labelEdge < 1.5f) 0xFF1A191A.toInt()
                        else lerpColor(0xFFEDE4D4.toInt(), primaryColorArgb, 0.14f)
                    }
                }

                pixels[y * gridSize + x] = out
            }
        }

        return toImageBitmap(pixels, gridSize, gridSize)
    }

    private fun vinylBaseColor(material: VinylMaterial, primaryColorArgb: Int): Int = when (material) {
        VinylMaterial.CLASSIC_BLACK -> 0xFF141518.toInt()
        VinylMaterial.TRANSLUCENT_AMBER -> 0xFF7D3A0D.toInt()
        VinylMaterial.ALBUM_SPLATTER -> lerpColor(0xFF161A26.toInt(), primaryColorArgb, 0.28f)
        VinylMaterial.CREAM_MARBLE -> 0xFFD9CBB3.toInt()
        VinylMaterial.MIDNIGHT_BLUE -> 0xFF132752.toInt()
    }

    private fun computeMaterialVinylPixel(
        material: VinylMaterial,
        rNorm: Float,
        angle: Float,
        dx: Float,
        dy: Float,
        dither: Float,
        primaryColorArgb: Int,
        tertiaryColorArgb: Int,
        noiseSeed: Int,
        splatterAngles: FloatArray,
        splatterWidths: FloatArray,
        splatterLengths: FloatArray,
        splatterIsTertiary: BooleanArray
    ): Int = when (material) {
        VinylMaterial.CLASSIC_BLACK -> {
            val sheen = 0.86f + 0.18f * (1f - rNorm)
            scaleBrightness(0xFF1A1C21.toInt(), sheen)
        }
        VinylMaterial.TRANSLUCENT_AMBER -> {
            val glow = valueNoise(dx * 0.045f, dy * 0.045f, noiseSeed)
            val edge = ((rNorm - 0.36f) / 0.58f).coerceIn(0f, 1f)
            val warmBase = lerpColor(0xFFC96814.toInt(), 0xFF562304.toInt(), edge * 0.65f + dither * 0.16f)
            lerpColor(warmBase, 0xFFFFB84D.toInt(), (glow * 0.34f).coerceIn(0f, 1f))
        }
        VinylMaterial.ALBUM_SPLATTER -> {
            // Deep translucent album-tinted wax so splatter streaks glow richly in dark & light modes.
            var c = lerpColor(0xFF161B28.toInt(), primaryColorArgb, 0.30f + dither * 0.06f)
            val edgeDepth = ((rNorm - 0.36f) / 0.58f).coerceIn(0f, 1f)
            c = lerpColor(c, lerpColor(0xFF0E121B.toInt(), primaryColorArgb, 0.18f), edgeDepth * 0.45f)
            // Artistic deterministic radial streaks + micro flecks (wrap angle delta cleanly to [-PI, PI])
            for (i in splatterAngles.indices) {
                val diff = abs(TurntableMath.normalizeAngleDeltaRad(angle - splatterAngles[i]))
                val reach = splatterLengths[i]
                val maxWidth = splatterWidths[i] * (0.5f + rNorm * 0.8f)
                if (diff < maxWidth && rNorm < reach) {
                    val streakCol = if (splatterIsTertiary[i]) {
                        lerpColor(tertiaryColorArgb, 0xFFF2ECE0.toInt(), 0.22f)
                    } else {
                        lerpColor(primaryColorArgb, 0xFFFFFFFF.toInt(), 0.10f)
                    }
                    val blend = (1f - diff / maxWidth).coerceIn(0f, 1f)
                    c = lerpColor(c, streakCol, (blend * 0.90f).coerceIn(0f, 1f))
                }
            }
            val fleck = hash2((dx * 0.9f).toInt(), (dy * 0.9f).toInt() + noiseSeed)
            if (fleck > 0.970f) {
                c = if (fleck > 0.985f) lerpColor(tertiaryColorArgb, 0xFFFFFFFF.toInt(), 0.25f) else primaryColorArgb
            }
            c
        }
        VinylMaterial.CREAM_MARBLE -> {
            val n1 = valueNoise(dx * 0.04f, dy * 0.04f, noiseSeed)
            val n2 = valueNoise(dx * 0.09f + n1 * 2.2f, dy * 0.09f, noiseSeed + 11)
            val marble = (n1 * 0.5f + n2 * 0.5f + dither * 0.1f).coerceIn(0f, 1f)
            when {
                marble > 0.68f -> lerpColor(0xFFEAE0CF.toInt(), 0xFF9F8F78.toInt(), (marble - 0.68f) * 2.4f)
                marble < 0.34f -> lerpColor(0xFFCBBBA2.toInt(), primaryColorArgb, 0.24f)
                else -> 0xFFECE3D3.toInt()
            }
        }
        VinylMaterial.MIDNIGHT_BLUE -> {
            val swirl = valueNoise(dx * 0.05f, dy * 0.05f, noiseSeed)
            val base = lerpColor(0xFF0E1F47.toInt(), 0xFF2858B5.toInt(), (swirl * 0.72f + (1f - rNorm) * 0.35f + dither * 0.14f).coerceIn(0f, 1f))
            if (swirl > 0.76f) lerpColor(base, 0xFF67B3F0.toInt(), 0.35f) else base
        }
    }

    /**
     * Generates the **stationary** high-bit pixel specular light cones & center spindle cap
     * overlaid on top of the spinning vinyl disc so reflections stay physically fixed to
     * room lamps while grooves, splatter, and artwork spin beneath!
     */
    fun generateVinylSheenOverlayBitmap(
        isDark: Boolean,
        material: VinylMaterial,
        primaryColorArgb: Int,
        brassAccentArgb: Int,
        gridSize: Int = 208
    ): ImageBitmap {
        val pixels = IntArray(gridSize * gridSize)
        val cx = gridSize / 2f
        val cy = gridSize / 2f
        val outerR = cx - 2f
        val grooveOuterR = outerR * 0.925f
        val labelR = outerR * 0.365f
        val spindleRingR = outerR * 0.068f
        val spindlePinR = outerR * 0.032f

        val isLightWax = material == VinylMaterial.CREAM_MARBLE
        val isRichColoredWax = material == VinylMaterial.ALBUM_SPLATTER ||
            material == VinylMaterial.TRANSLUCENT_AMBER ||
            material == VinylMaterial.MIDNIGHT_BLUE
        val specularTint = when {
            isLightWax -> 0xFFFFFFFF.toInt()
            material == VinylMaterial.ALBUM_SPLATTER -> lerpColor(0xFFFFFFFF.toInt(), primaryColorArgb, 0.35f)
            material == VinylMaterial.TRANSLUCENT_AMBER -> 0xFFFFDDA0.toInt()
            material == VinylMaterial.MIDNIGHT_BLUE -> 0xFFB8DEFF.toInt()
            else -> lerpColor(0xFFFFFFFF.toInt(), primaryColorArgb, 0.22f)
        }

        for (y in 0 until gridSize) {
            for (x in 0 until gridSize) {
                val dx = x + 0.5f - cx
                val dy = y + 0.5f - cy
                val r = hypot(dx, dy)
                if (r > outerR) continue

                val angle = atan2(dy.toDouble(), dx.toDouble()).toFloat()
                val d = bayerOffset(x, y)

                var pixel = 0

                if (r in labelR..grooveOuterR) {
                    // Dual opposing pixel-stepped specular light cones (upper-left & lower-right)
                    val sheenAngle = angle + 0.72f
                    val doubleLobe = abs(cos(sheenAngle)).let { c ->
                        val pow = c * c * c * c * c
                        pow
                    }
                    // Subtle secondary cross glint
                    val crossLobe = abs(cos(sheenAngle + 0.38f)).let { c -> c * c * c * c * c * c * c * c * 0.28f }
                    val peakScale = when {
                        isLightWax -> 0.14f
                        isRichColoredWax -> 0.14f
                        isDark -> 0.24f
                        else -> 0.20f
                    }
                    val maxAlpha = if (isLightWax || isRichColoredWax) 0.20f else 0.32f
                    val intensity = (doubleLobe + crossLobe) * peakScale

                    val quantized = ((intensity * 6f + d * 0.65f).roundToInt() / 6f).coerceIn(0f, maxAlpha)
                    if (quantized > 0.03f) {
                        pixel = withAlpha(specularTint, (quantized * 255f).roundToInt())
                    }
                }

                // Subtle top-left bevel highlight on outer platter rim
                if (r in (outerR - 2.2f)..outerR) {
                    val rimSheen = ((cos(angle + 2.35f) * 0.5f + 0.5f) * 0.45f).coerceIn(0f, 0.45f)
                    if (rimSheen > 0.18f + d * 0.1f) {
                        pixel = blendArgb(pixel, withAlpha(0xFFFFFFFF.toInt(), (rimSheen * 170f).roundToInt()))
                    }
                }

                // Machined inner center spindle recess & brushed metallic pin
                if (r <= spindleRingR) {
                    pixel = when {
                        r <= spindlePinR -> {
                            val hi = if (dx + dy < 0f) 0xFFF3F4F6.toInt() else 0xFF8C9098.toInt()
                            lerpColor(hi, brassAccentArgb, 0.30f)
                        }
                        r <= spindlePinR + 1.6f -> 0xFF17181B.toInt()
                        else -> {
                            val shade = if (dx + dy < 0f) 0xFFB8BDC7.toInt() else 0xFF565B64.toInt()
                            lerpColor(shade, brassAccentArgb, 0.24f)
                        }
                    }
                }

                pixels[y * gridSize + x] = pixel
            }
        }

        return toImageBitmap(pixels, gridSize, gridSize)
    }

    /**
     * Generates the crisp high-bit pixel turntable **Plinth** background matching all 4
     * [PlinthStyle] finishes: wood grain walnut, brushed graphite, satin silver aluminum,
     * and dynamic Material You anodized surface — complete with recessed circular platter cavity,
     * corner slotted Braun chassis screws, and warm power indicator dot.
     */
    fun generatePlinthBitmap(
        style: PlinthStyle,
        surfaceColorArgb: Int,
        bevelColorArgb: Int,
        accentColorArgb: Int,
        isDark: Boolean,
        gridSize: Int = 224
    ): ImageBitmap {
        val pixels = IntArray(gridSize * gridSize)
        val cx = gridSize * 0.46f
        val cy = gridSize * 0.52f
        val wellR = gridSize * 0.415f
        val cornerR = gridSize * 0.052f
        val maxHalf = gridSize / 2f

        val baseColor = when (style) {
            PlinthStyle.DYNAMIC_SURFACE -> surfaceColorArgb
            PlinthStyle.BRUSHED_GRAPHITE -> if (isDark) 0xFF21242B.toInt() else 0xFF343841.toInt()
            PlinthStyle.WARM_WALNUT -> if (isDark) 0xFF4A2E1B.toInt() else 0xFF7B4D2B.toInt()
            PlinthStyle.SILVER_ALUMINUM -> if (isDark) 0xFF9EA4AE.toInt() else 0xFFD8DCE2.toInt()
        }

        for (y in 0 until gridSize) {
            for (x in 0 until gridSize) {
                // Rounded rectangle signed distance mask for clean pixel plinth corners
                val qx = max(abs(x + 0.5f - maxHalf) - (maxHalf - cornerR), 0f)
                val qy = max(abs(y + 0.5f - maxHalf) - (maxHalf - cornerR), 0f)
                val cornerDist = hypot(qx, qy)
                if (cornerDist > cornerR) continue

                val d = bayerOffset(x, y)
                var col = baseColor

                // Material surface texture
                col = when (style) {
                    PlinthStyle.WARM_WALNUT -> {
                        val grain = valueNoise(x * 0.03f, y * 0.24f, 42)
                        val streak = sin((y * 0.45f) + grain * 4.2f) * 0.5f + 0.5f
                        val woodFactor = 0.78f + streak * 0.30f + d * 0.06f
                        scaleBrightness(col, woodFactor)
                    }
                    PlinthStyle.BRUSHED_GRAPHITE, PlinthStyle.SILVER_ALUMINUM -> {
                        val brush = (hash2(y, 99) - 0.5f) * 0.085f
                        val grad = ((gridSize - y).toFloat() / gridSize) * 0.12f - 0.05f
                        scaleBrightness(col, 1f + brush + grad + d * 0.03f)
                    }
                    PlinthStyle.DYNAMIC_SURFACE -> {
                        val micro = (hash2(x, y + 7) - 0.5f) * 0.03f
                        val light = (1f - (x + y) / (gridSize * 2f)) * 0.09f - 0.03f
                        scaleBrightness(col, 1f + micro + light + d * 0.025f)
                    }
                }

                // Crisp 1-2px Braun beveled outer rim
                val edgeDist = min(min(x, gridSize - 1 - x), min(y, gridSize - 1 - y)).toFloat()
                if (cornerDist > cornerR - 1.5f || edgeDist < 1.5f) {
                    col = if (x + y < gridSize) scaleBrightness(col, 1.24f) else scaleBrightness(col, 0.70f)
                } else if (edgeDist < 2.5f) {
                    col = lerpColor(col, bevelColorArgb, 0.25f)
                }

                // Recessed circular platter well with directional cavity shadow
                val distCenter = hypot(x + 0.5f - cx, y + 0.5f - cy)
                if (distCenter < wellR + 3.5f) {
                    col = when {
                        distCenter < wellR -> {
                            // Deep recessed shadow ring where turntable platter floats
                            val wellBase = 0xFF0A0B0E.toInt()
                            if (distCenter > wellR - 4f) wellBase else scaleBrightness(wellBase, 1.35f)
                        }
                        distCenter < wellR + 1.8f -> {
                            val angle = atan2((y + 0.5f - cy).toDouble(), (x + 0.5f - cx).toDouble()).toFloat()
                            val rimLight = if (cos(angle + 2.3f) > 0f) 0.74f else 1.22f
                            scaleBrightness(col, rimLight)
                        }
                        else -> scaleBrightness(col, 0.90f)
                    }
                }

                pixels[y * gridSize + x] = col
            }
        }

        // Three visible machined Braun chassis screws (top-right corner is reserved for the tonearm gimbal baseplate)
        val screwInset = (gridSize * 0.055f).toInt()
        val screwCoords = listOf(
            screwInset to screwInset,
            screwInset to (gridSize - screwInset),
            (gridSize - screwInset) to (gridSize - screwInset)
        )
        for ((sx, sy) in screwCoords) {
            for (dy in -2..2) {
                for (dx in -2..2) {
                    val d2 = dx * dx + dy * dy
                    val px = sx + dx
                    val py = sy + dy
                    if (px in 0 until gridSize && py in 0 until gridSize && d2 <= 5) {
                        pixels[py * gridSize + px] = when {
                            dx == dy -> 0xFF282B31.toInt() // crisp diagonal screw slot
                            dx + dy < 0 -> 0xFFC5C9D0.toInt()
                            else -> 0xFF5D626B.toInt()
                        }
                    }
                }
            }
        }

        // Crisp subtle bottom-left analog deck power pilot light
        val ledX = (gridSize * 0.105f).toInt()
        val ledY = (gridSize * 0.905f).toInt()
        for (dy in -2..2) {
            for (dx in -2..2) {
                val px = ledX + dx
                val py = ledY + dy
                if (px in 0 until gridSize && py in 0 until gridSize) {
                    val dist = hypot(dx.toFloat(), dy.toFloat())
                    if (dist <= 2.4f) {
                        pixels[py * gridSize + px] = when {
                            dist < 1.1f -> lerpColor(accentColorArgb, 0xFFFFFFFF.toInt(), 0.45f)
                            dist < 1.8f -> accentColorArgb
                            else -> withAlpha(accentColorArgb, 110)
                        }
                    }
                }
            }
        }

        // Laser-engraved pixel-crisp `PLTR-01` deck model badge on lower-right anodized plate
        val isBrightDeck = style == PlinthStyle.SILVER_ALUMINUM || (!isDark && style == PlinthStyle.DYNAMIC_SURFACE)
        val engraveShadow = if (isBrightDeck) withAlpha(0xFFFFFFFF.toInt(), 130) else withAlpha(0xFF000000.toInt(), 145)
        val engraveInk = if (isBrightDeck) withAlpha(0xFF262A31.toInt(), 170) else withAlpha(0xFFDCE1EA.toInt(), 155)
        val badgeCenterX = (gridSize * 0.805f).toInt()
        val badgeTopY = (gridSize * 0.896f).toInt()
        drawPixelText(pixels, gridSize, "PLTR-01", badgeCenterX, badgeTopY + 1, engraveShadow, 1)
        drawPixelText(pixels, gridSize, "PLTR-01", badgeCenterX, badgeTopY, engraveInk, 1)

        return toImageBitmap(pixels, gridSize, gridSize)
    }

    /**
     * Generates a crisp **high-bit pixel art articulated S-curved audiophile tonearm**
     * snapped to the exact same logical pixel grid as the plinth (`224x224`) so every pixel
     * edge stays razor-sharp at any arm angle!
     *
     * Pivot rests neatly at upper-right (`0.89, 0.14`) and sweeps cleanly from parked
     * outside the platter (`r = 1.07R`) to outer lead-in (`0.91R`) and inner runout (`0.42R`).
     */
    fun generateTonearmBitmap(
        armProgressAngleDeg: Float,
        isPlaying: Boolean,
        isNeedleDropped: Boolean,
        accentLedArgb: Int,
        brassAccentArgb: Int,
        gridSize: Int = 224
    ): ImageBitmap {
        val pixels = IntArray(gridSize * gridSize)

        // Normalized pivot positioned neatly in upper-right plinth deck area.
        val px = gridSize * 0.865f
        val py = gridSize * 0.165f
        val armLen = gridSize * 0.495f

        // Map logical TurntableMath angle into physical sweep direction around the platter.
        // Parked = ~84° (resting outside the platter lip on its cradle).
        // Outer lead-in groove = ~95.5° (r ≈ 0.365); Inner runout groove = ~117.5° (r ≈ 0.169).
        val physicalDeg = if (!isNeedleDropped) {
            84f + ((armProgressAngleDeg - TurntableMath.PARKED_ANGLE_DEG) * 0.30f).coerceIn(-3f, 8f)
        } else {
            val t = TurntableMath.progressForTonearmAngle(armProgressAngleDeg)
            95.5f + t * 22.0f
        }
        val rad = (physicalDeg * PI / 180.0).toFloat()
        val cosA = cos(rad)
        val sinA = sin(rad)
        // Perpendicular unit vector pointing left/right relative to arm axis.
        val perpX = -sinA
        val perpY = cosA

        // Lift offset creates realistic floating shadow when needle is raised off wax.
        val shadowOffsetX = if (isNeedleDropped) 3.5f else 6.8f
        val shadowOffsetY = if (isNeedleDropped) 4.2f else 8.2f
        val shadowAlpha = if (isNeedleDropped) 110 else 68

        fun plotDisc(fx: Float, fy: Float, radius: Float, color: Int, blend: Boolean = true) {
            val minX = (fx - radius - 1f).toInt().coerceAtLeast(0)
            val maxX = (fx + radius + 1f).toInt().coerceAtMost(gridSize - 1)
            val minY = (fy - radius - 1f).toInt().coerceAtLeast(0)
            val maxY = (fy + radius + 1f).toInt().coerceAtMost(gridSize - 1)
            val rSq = radius * radius
            for (y in minY..maxY) {
                for (x in minX..maxX) {
                    val ddx = x + 0.5f - fx
                    val ddy = y + 0.5f - fy
                    if (ddx * ddx + ddy * ddy <= rSq) {
                        val idx = y * gridSize + x
                        pixels[idx] = if (blend) blendArgb(pixels[idx], color) else color
                    }
                }
            }
        }

        fun plotMetallicSegment(
            x0: Float,
            y0: Float,
            x1: Float,
            y1: Float,
            halfWidth: Float,
            baseLight: Int,
            baseDark: Int,
            withShadow: Boolean = true
        ) {
            val segLen = hypot(x1 - x0, y1 - y0).coerceAtLeast(1f)
            val steps = (segLen * 2f).toInt()
            val nx = -(y1 - y0) / segLen
            val ny = (x1 - x0) / segLen
            if (withShadow) {
                for (i in 0..steps) {
                    val t = i.toFloat() / steps
                    val cx = x0 + (x1 - x0) * t + shadowOffsetX
                    val cy = y0 + (y1 - y0) * t + shadowOffsetY
                    plotDisc(cx, cy, halfWidth + 1.0f, withAlpha(0xFF000000.toInt(), shadowAlpha))
                }
            }
            for (i in 0..steps) {
                val t = i.toFloat() / steps
                val cx = x0 + (x1 - x0) * t
                val cy = y0 + (y1 - y0) * t
                // Dark border edge
                plotDisc(cx, cy, halfWidth + 0.45f, 0xFF1F2227.toInt(), blend = false)
                // Cylindrical brushed body
                plotDisc(cx + nx * 0.4f, cy + ny * 0.4f, (halfWidth - 0.35f).coerceAtLeast(0.6f), baseDark, blend = false)
                // Specular highlight strip along one side
                plotDisc(cx - nx * (halfWidth * 0.38f), cy - ny * (halfWidth * 0.38f), (halfWidth * 0.45f).coerceAtLeast(0.5f), baseLight, blend = false)
            }
        }

        // Compute S-curved tonearm centerline points (Technics / Braun profile).
        val sSamples = 36
        val curveX = FloatArray(sSamples + 1)
        val curveY = FloatArray(sSamples + 1)
        for (i in 0..sSamples) {
            val t = i.toFloat() / sSamples
            val along = t * (armLen * 0.84f)
            // Smooth S-bend deflection peaking right then left before entering angled headshell.
            val sway = sin(t * PI.toFloat() * 1.9f) * (gridSize * 0.036f) * (1f - t * 0.12f)
            curveX[i] = px + cosA * along + perpX * sway
            curveY[i] = py + sinA * along + perpY * sway
        }

        // 1. Cast full S-arm drop shadow first
        for (i in 0 until sSamples) {
            val sx = curveX[i] + shadowOffsetX
            val sy = curveY[i] + shadowOffsetY
            plotDisc(sx, sy, 3.0f, withAlpha(0xFF000000.toInt(), shadowAlpha))
        }

        // 2. Stationary tiny molded tonearm rest cradle positioned along the 84° parked arc
        val cradleRad = (84.0 * PI / 180.0).toFloat()
        val cradleX = px + cos(cradleRad) * (armLen * 0.68f)
        val cradleY = py + sin(cradleRad) * (armLen * 0.68f)
        plotDisc(cradleX, cradleY, 4.8f, 0xFF202227.toInt())
        plotDisc(cradleX - 0.8f, cradleY - 0.8f, 3.2f, 0xFF454952.toInt())

        // 3. Gimbal outer base plate & anti-skate ring
        val baseR = gridSize * 0.095f
        plotDisc(px + 2f, py + 3f, baseR + 1.5f, withAlpha(0xFF000000.toInt(), 110))
        plotDisc(px, py, baseR, 0xFF262A31.toInt(), blend = false)
        plotDisc(px, py, baseR - 2.0f, 0xFF3E434D.toInt(), blend = false)
        // Concentric metallic trim ring
        plotDisc(px - 0.5f, py - 0.5f, baseR * 0.78f, 0xFF676D78.toInt(), blend = false)
        plotDisc(px, py, baseR * 0.68f, 0xFF2D3138.toInt(), blend = false)

        // Small anti-skate dial beside gimbal
        val dialX = px - baseR * 0.88f
        val dialY = py + baseR * 0.62f
        plotDisc(dialX, dialY, 4.4f, 0xFF1F2227.toInt(), blend = false)
        plotDisc(dialX, dialY, 3.1f, brassAccentArgb, blend = false)

        // 4. Counterweight & knurled tracking-force barrel behind pivot
        val tailX = px - cosA * (armLen * 0.21f)
        val tailY = py - sinA * (armLen * 0.21f)
        plotMetallicSegment(px, py, tailX, tailY, halfWidth = 2.6f, baseLight = 0xFFD9DEE5.toInt(), baseDark = 0xFF7D838D.toInt())
        val cw0X = px - cosA * (armLen * 0.085f)
        val cw0Y = py - sinA * (armLen * 0.085f)
        val cw1X = px - cosA * (armLen * 0.195f)
        val cw1Y = py - sinA * (armLen * 0.195f)
        plotMetallicSegment(cw0X, cw0Y, cw1X, cw1Y, halfWidth = 6.2f, baseLight = 0xFFCFD4DC.toInt(), baseDark = 0xFF474C56.toInt())
        // Crisp brass tracking-force collar ring
        val ringX = px - cosA * (armLen * 0.105f)
        val ringY = py - sinA * (armLen * 0.105f)
        plotMetallicSegment(
            ringX - cosA * 1.2f,
            ringY - sinA * 1.2f,
            ringX + cosA * 1.2f,
            ringY + sinA * 1.2f,
            halfWidth = 6.5f,
            baseLight = brassAccentArgb,
            baseDark = scaleBrightness(brassAccentArgb, 0.72f),
            withShadow = false
        )

        // 5. Crisp pixel S-curved tonearm tube
        for (i in 0 until sSamples) {
            plotMetallicSegment(
                curveX[i],
                curveY[i],
                curveX[i + 1],
                curveY[i + 1],
                halfWidth = 2.0f,
                baseLight = 0xFFF1F3F6.toInt(),
                baseDark = 0xFF8E95A0.toInt(),
                withShadow = false
            )
        }

        // 6. Central gimbal yoke housing & bearing cap drawn crisp above tube root
        plotDisc(px, py, baseR * 0.50f, 0xFF1F2329.toInt(), blend = false)
        plotDisc(px - 0.8f, py - 0.8f, baseR * 0.41f, 0xFFB8BEC8.toInt(), blend = false)
        plotDisc(px, py, baseR * 0.30f, 0xFF393E47.toInt(), blend = false)
        plotDisc(px - 0.5f, py - 0.5f, baseR * 0.14f, brassAccentArgb, blend = false)

        // 7. Offset angled headshell, finger lift tab, cartridge & glowing pixel stylus LED
        val neckX = curveX[sSamples]
        val neckY = curveY[sSamples]
        val headAngle = rad + 0.30f // angled toward groove tangent
        val hCos = cos(headAngle)
        val hSin = sin(headAngle)
        val headLen = armLen * 0.18f
        val tipX = neckX + hCos * headLen
        val tipY = neckY + hSin * headLen

        // Headshell body shadow + anodized shell
        plotMetallicSegment(neckX, neckY, tipX, tipY, halfWidth = 4.6f, baseLight = 0xFF535864.toInt(), baseDark = 0xFF1C1F24.toInt())

        // Little brushed silver finger-lift tab extending right
        val liftBaseX = neckX + hCos * (headLen * 0.55f)
        val liftBaseY = neckY + hSin * (headLen * 0.55f)
        val liftTipX = liftBaseX - hSin * 9f + hCos * 2f
        val liftTipY = liftBaseY + hCos * 9f + hSin * 2f
        plotMetallicSegment(liftBaseX, liftBaseY, liftTipX, liftTipY, halfWidth = 1.2f, baseLight = 0xFFF2F4F7.toInt(), baseDark = 0xFF8C929C.toInt())

        // Cartridge mounting screws (dual crisp brass dots)
        val s1X = neckX + hCos * (headLen * 0.42f)
        val s1Y = neckY + hSin * (headLen * 0.42f)
        plotDisc(s1X - hSin * 2.2f, s1Y + hCos * 2.2f, 1.2f, 0xFFD9DEE5.toInt(), blend = false)
        plotDisc(s1X + hSin * 2.2f, s1Y - hCos * 2.2f, 1.2f, 0xFFD9DEE5.toInt(), blend = false)

        // Glowing micro-stylus / tracking beacon LED when playing!
        val ledColor = if (isPlaying) accentLedArgb else 0xFF5D626B.toInt()
        val glowRadius = if (isPlaying) 8.5f else 3.0f
        if (isPlaying) {
            for (rStep in 8 downTo 2) {
                val frac = rStep / glowRadius
                val a = ((1f - frac) * 110f).roundToInt().coerceIn(0, 120)
                plotDisc(tipX, tipY, rStep.toFloat(), withAlpha(ledColor, a))
            }
        }
        plotDisc(tipX, tipY, 2.3f, ledColor, blend = false)
        if (isPlaying) {
            plotDisc(tipX - 0.5f, tipY - 0.5f, 1.1f, lerpColor(ledColor, 0xFFFFFFFF.toInt(), 0.7f), blend = false)
        }

        return toImageBitmap(pixels, gridSize, gridSize)
    }

    /**
     * Generates a compact high-bit pixel spinning vinyl icon bitmap for [MiniTurntableBar].
     */
    fun generateMiniVinylDiscBitmap(
        material: VinylMaterial,
        primaryColorArgb: Int,
        tertiaryColorArgb: Int,
        seed: Long,
        gridSize: Int = 56
    ): ImageBitmap {
        return generateVinylDiscBitmap(
            material = material,
            primaryColorArgb = primaryColorArgb,
            tertiaryColorArgb = tertiaryColorArgb,
            seed = seed,
            showStrobeDots = false,
            strobeDotArgb = primaryColorArgb,
            gridSize = gridSize
        )
    }
}
