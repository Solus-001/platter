package dev.platter.vinyl.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import dev.platter.vinyl.model.ThemeSource
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt

/** Default Catppuccin Mauve seed used when album art color has not been extracted yet. */
const val DEFAULT_PLATTER_SEED_ARGB: Int = 0xFFCBA6F7.toInt()

/** Extended audiophile / fine-grained pixel hardware tokens complementing [ColorScheme]. */
@Immutable
data class PlatterExtendedColors(
    val vinylSpecular: Color,
    val plinthSurface: Color,
    val plinthBevel: Color,
    val plinthShadow: Color,
    val brassAccent: Color,
    val needleLedActive: Color,
    val needleLedIdle: Color,
    val strobeDot: Color,
    val hiResContainer: Color,
    val hiResContent: Color,
    val pixelHighlight: Color
)

/** Pure-Kotlin WCAG 2.1 relative luminance in `[0.0, 1.0]` for an ARGB color integer. */
fun relativeLuminanceArgb(argb: Int): Double {
    fun channel(c: Int): Double {
        val s = (c and 0xFF) / 255.0
        return if (s <= 0.03928) s / 12.92 else ((s + 0.055) / 1.055).pow(2.4)
    }
    return 0.2126 * channel(argb ushr 16) + 0.7152 * channel(argb ushr 8) + 0.0722 * channel(argb)
}

/** Pure-Kotlin WCAG 2.1 contrast ratio between two ARGB colors, in `[1.0, 21.0]`. */
fun contrastRatioArgb(foregroundArgb: Int, backgroundArgb: Int): Double {
    val l1 = relativeLuminanceArgb(foregroundArgb)
    val l2 = relativeLuminanceArgb(backgroundArgb)
    return (max(l1, l2) + 0.05) / (min(l1, l2) + 0.05)
}

/** WCAG 2.1 contrast ratio between two Compose [Color] values. */
fun contrastRatio(foreground: Color, background: Color): Double =
    contrastRatioArgb(foreground.toArgbInt(), background.toArgbInt())

internal fun Color.toArgbInt(): Int {
    val a = (alpha * 255f).roundToInt().coerceIn(0, 255)
    val r = (red * 255f).roundToInt().coerceIn(0, 255)
    val g = (green * 255f).roundToInt().coerceIn(0, 255)
    val b = (blue * 255f).roundToInt().coerceIn(0, 255)
    return (a shl 24) or (r shl 16) or (g shl 8) or b
}

internal data class Hsl(val h: Float, val s: Float, val l: Float)

internal fun argbToHsl(argb: Int): Hsl {
    val r = ((argb ushr 16) and 0xFF) / 255f
    val g = ((argb ushr 8) and 0xFF) / 255f
    val b = (argb and 0xFF) / 255f
    val maxC = max(r, max(g, b))
    val minC = min(r, min(g, b))
    val delta = maxC - minC
    val l = (maxC + minC) * 0.5f
    if (delta == 0f) return Hsl(0f, 0f, l)
    val s = if (l > 0.5f) delta / (2f - maxC - minC) else delta / (maxC + minC)
    val rawH = when (maxC) {
        r -> ((g - b) / delta) + if (g < b) 6f else 0f
        g -> ((b - r) / delta) + 2f
        else -> ((r - g) / delta) + 4f
    }
    return Hsl((rawH * 60f) % 360f, s.coerceIn(0f, 1f), l.coerceIn(0f, 1f))
}

internal fun hslToArgb(h: Float, s: Float, l: Float, alpha: Int = 255): Int {
    val hue = ((h % 360f) + 360f) % 360f
    val sat = s.coerceIn(0f, 1f)
    val lig = l.coerceIn(0f, 1f)
    if (sat == 0f) {
        val v = (lig * 255f).roundToInt().coerceIn(0, 255)
        return (alpha shl 24) or (v shl 16) or (v shl 8) or v
    }
    val c = (1f - abs(2f * lig - 1f)) * sat
    val x = c * (1f - abs((hue / 60f) % 2f - 1f))
    val m = lig - c * 0.5f
    val (r1, g1, b1) = when {
        hue < 60f -> Triple(c, x, 0f)
        hue < 120f -> Triple(x, c, 0f)
        hue < 180f -> Triple(0f, c, x)
        hue < 240f -> Triple(0f, x, c)
        hue < 300f -> Triple(x, 0f, c)
        else -> Triple(c, 0f, x)
    }
    return (alpha shl 24) or
        (((r1 + m) * 255f).roundToInt().coerceIn(0, 255) shl 16) or
        (((g1 + m) * 255f).roundToInt().coerceIn(0, 255) shl 8) or
        ((b1 + m) * 255f).roundToInt().coerceIn(0, 255)
}

internal fun ensureContrastArgb(
    candidateArgb: Int,
    backgroundArgb: Int,
    minRatio: Double = 4.6
): Int {
    if (contrastRatioArgb(candidateArgb, backgroundArgb) >= minRatio) return candidateArgb
    val bgLum = relativeLuminanceArgb(backgroundArgb)
    val hsl = argbToHsl(candidateArgb)
    val directions = if (bgLum < 0.35) listOf(1f, -1f) else listOf(-1f, 1f)
    var best = candidateArgb
    var bestRatio = contrastRatioArgb(candidateArgb, backgroundArgb)
    for (dir in directions) {
        var step = 1
        while (step <= 40) {
            val newL = (hsl.l + dir * step * 0.025f).coerceIn(0.02f, 0.98f)
            val softenedSat = if (newL > 0.9f || newL < 0.1f) hsl.s * 0.5f else hsl.s
            val probe = hslToArgb(hsl.h, softenedSat, newL)
            val ratio = contrastRatioArgb(probe, backgroundArgb)
            if (ratio >= minRatio) return probe
            if (ratio > bestRatio) {
                bestRatio = ratio
                best = probe
            }
            step++
        }
    }
    val white = 0xFFFFFFFF.toInt()
    val nearBlack = 0xFF0E0E10.toInt()
    val wr = contrastRatioArgb(white, backgroundArgb)
    val br = contrastRatioArgb(nearBlack, backgroundArgb)
    return if (wr >= br && wr > bestRatio) white else if (br > bestRatio) nearBlack else best
}

/**
 * Pure-Kotlin helper assembling a WCAG-verified [ColorScheme] from Ghostty terminal hex colors.
 */
private fun ghosttyDark(
    base: Long,
    mantle: Long,
    crust: Long,
    surface0: Long,
    surface1: Long,
    surface2: Long,
    text: Long,
    subtext: Long,
    primary: Long,
    secondary: Long,
    tertiary: Long,
    error: Long = 0xFFF38BA8
): ColorScheme {
    val bgArgb = base.toInt()
    val pArgb = ensureContrastArgb(primary.toInt(), bgArgb, minRatio = 4.8)
    val onP = ensureContrastArgb(crust.toInt(), pArgb, minRatio = 5.0)
    val pCont = surface1.toInt()
    val onPCont = ensureContrastArgb(pArgb, pCont, minRatio = 4.6)

    val sArgb = ensureContrastArgb(secondary.toInt(), bgArgb, minRatio = 4.6)
    val onS = ensureContrastArgb(crust.toInt(), sArgb, minRatio = 5.0)
    val sCont = surface0.toInt()
    val onSCont = ensureContrastArgb(text.toInt(), sCont, minRatio = 5.0)

    val tArgb = ensureContrastArgb(tertiary.toInt(), bgArgb, minRatio = 4.6)
    val onT = ensureContrastArgb(crust.toInt(), tArgb, minRatio = 5.0)
    val tCont = surface0.toInt()
    val onTCont = ensureContrastArgb(tArgb, tCont, minRatio = 4.6)

    val onSurf = ensureContrastArgb(text.toInt(), surface2.toInt(), minRatio = 4.8)
    val onSurfVar = ensureContrastArgb(subtext.toInt(), surface0.toInt(), minRatio = 4.6)
    val errArgb = ensureContrastArgb(error.toInt(), bgArgb, minRatio = 4.6)
    val onErr = ensureContrastArgb(crust.toInt(), errArgb, minRatio = 5.0)

    return darkColorScheme(
        primary = Color(pArgb),
        onPrimary = Color(onP),
        primaryContainer = Color(pCont),
        onPrimaryContainer = Color(onPCont),
        secondary = Color(sArgb),
        onSecondary = Color(onS),
        secondaryContainer = Color(sCont),
        onSecondaryContainer = Color(onSCont),
        tertiary = Color(tArgb),
        onTertiary = Color(onT),
        tertiaryContainer = Color(tCont),
        onTertiaryContainer = Color(onTCont),
        background = Color(bgArgb),
        onBackground = Color(onSurf),
        surface = Color(bgArgb),
        onSurface = Color(onSurf),
        surfaceVariant = Color(surface1.toInt()),
        onSurfaceVariant = Color(onSurfVar),
        surfaceContainerLowest = Color(crust.toInt()),
        surfaceContainerLow = Color(mantle.toInt()),
        surfaceContainer = Color(surface0.toInt()),
        surfaceContainerHigh = Color(surface1.toInt()),
        surfaceContainerHighest = Color(surface2.toInt()),
        outline = Color(surface2.toInt()),
        outlineVariant = Color(surface1.toInt()),
        error = Color(errArgb),
        onError = Color(onErr),
        errorContainer = Color(surface0.toInt()),
        onErrorContainer = Color(errArgb),
        inverseSurface = Color(onSurf),
        inverseOnSurface = Color(bgArgb),
        inversePrimary = Color(pArgb),
        scrim = Color(0xFF000000)
    )
}

private fun ghosttyLight(
    base: Long,
    mantle: Long,
    crust: Long,
    surface0: Long,
    surface1: Long,
    surface2: Long,
    text: Long,
    subtext: Long,
    primary: Long,
    secondary: Long,
    tertiary: Long,
    error: Long = 0xFFD20F39
): ColorScheme {
    val bgArgb = base.toInt()
    val pArgb = ensureContrastArgb(primary.toInt(), bgArgb, minRatio = 4.9)
    val onP = ensureContrastArgb(0xFFFFFFFF.toInt(), pArgb, minRatio = 5.0)
    val pCont = surface0.toInt()
    val onPCont = ensureContrastArgb(pArgb, pCont, minRatio = 4.7)

    val sArgb = ensureContrastArgb(secondary.toInt(), bgArgb, minRatio = 4.7)
    val onS = ensureContrastArgb(0xFFFFFFFF.toInt(), sArgb, minRatio = 4.9)
    val sCont = surface0.toInt()
    val onSCont = ensureContrastArgb(text.toInt(), sCont, minRatio = 5.0)

    val tArgb = ensureContrastArgb(tertiary.toInt(), bgArgb, minRatio = 4.7)
    val onT = ensureContrastArgb(0xFFFFFFFF.toInt(), tArgb, minRatio = 4.9)
    val tCont = surface0.toInt()
    val onTCont = ensureContrastArgb(tArgb, tCont, minRatio = 4.7)

    val onSurf = ensureContrastArgb(text.toInt(), surface2.toInt(), minRatio = 4.8)
    val onSurfVar = ensureContrastArgb(subtext.toInt(), surface1.toInt(), minRatio = 4.6)
    val errArgb = ensureContrastArgb(error.toInt(), bgArgb, minRatio = 4.8)

    return lightColorScheme(
        primary = Color(pArgb),
        onPrimary = Color(onP),
        primaryContainer = Color(pCont),
        onPrimaryContainer = Color(onPCont),
        secondary = Color(sArgb),
        onSecondary = Color(onS),
        secondaryContainer = Color(sCont),
        onSecondaryContainer = Color(onSCont),
        tertiary = Color(tArgb),
        onTertiary = Color(onT),
        tertiaryContainer = Color(tCont),
        onTertiaryContainer = Color(onTCont),
        background = Color(bgArgb),
        onBackground = Color(onSurf),
        surface = Color(bgArgb),
        onSurface = Color(onSurf),
        surfaceVariant = Color(surface1.toInt()),
        onSurfaceVariant = Color(onSurfVar),
        surfaceContainerLowest = Color(0xFFFFFFFF),
        surfaceContainerLow = Color(mantle.toInt()),
        surfaceContainer = Color(surface0.toInt()),
        surfaceContainerHigh = Color(surface1.toInt()),
        surfaceContainerHighest = Color(surface2.toInt()),
        outline = Color(surface2.toInt()),
        outlineVariant = Color(crust.toInt()),
        error = Color(errArgb),
        onError = Color(0xFFFFFFFF),
        errorContainer = Color(surface0.toInt()),
        onErrorContainer = Color(errArgb),
        inverseSurface = Color(text.toInt()),
        inverseOnSurface = Color(bgArgb),
        inversePrimary = Color(pArgb),
        scrim = Color(0xFF000000)
    )
}

// -----------------------------------------------------------------------------
// Iconic Ghostty Terminal Theme Pack (all 13 authentic handcrafted palettes)
// -----------------------------------------------------------------------------

val CatppuccinMochaColorScheme: ColorScheme = ghosttyDark(
    base = 0xFF1E1E2E, mantle = 0xFF181825, crust = 0xFF11111B,
    surface0 = 0xFF313244, surface1 = 0xFF45475A, surface2 = 0xFF585B70,
    text = 0xFFCDD6F4, subtext = 0xFFA6ADC8,
    primary = 0xFFCBA6F7, secondary = 0xFF89B4FA, tertiary = 0xFFA6E3A1, error = 0xFFF38BA8
)

val CatppuccinMacchiatoColorScheme: ColorScheme = ghosttyDark(
    base = 0xFF24273A, mantle = 0xFF1E2030, crust = 0xFF181926,
    surface0 = 0xFF363A4F, surface1 = 0xFF494D64, surface2 = 0xFF5B6078,
    text = 0xFFCAD3F5, subtext = 0xFFA5ADCB,
    primary = 0xFFC6A0F6, secondary = 0xFF8AADF4, tertiary = 0xFFA6DA95, error = 0xFFED8796
)

val CatppuccinFrappeColorScheme: ColorScheme = ghosttyDark(
    base = 0xFF303446, mantle = 0xFF292C3C, crust = 0xFF232634,
    surface0 = 0xFF414559, surface1 = 0xFF51576D, surface2 = 0xFF626880,
    text = 0xFFC6D0F5, subtext = 0xFFB5BFE2,
    primary = 0xFFCA9EE6, secondary = 0xFF8CAAEE, tertiary = 0xFFA6D189, error = 0xFFE78284
)

val CatppuccinLatteColorScheme: ColorScheme = ghosttyLight(
    base = 0xFFEFF1F5, mantle = 0xFFE6E9EF, crust = 0xFFDCE0E8,
    surface0 = 0xFFCCD0DA, surface1 = 0xFFBCC0CC, surface2 = 0xFFACB0BE,
    text = 0xFF4C4F69, subtext = 0xFF4C4F69,
    primary = 0xFF8839EF, secondary = 0xFF1E66F5, tertiary = 0xFF177F4C, error = 0xFFD20F39
)

val GruvboxDarkColorScheme: ColorScheme = ghosttyDark(
    base = 0xFF282828, mantle = 0xFF1D2021, crust = 0xFF141617,
    surface0 = 0xFF3C3836, surface1 = 0xFF504945, surface2 = 0xFF665C54,
    text = 0xFFEBDBB2, subtext = 0xFFBDAE93,
    primary = 0xFFFABD2F, secondary = 0xFFFE8019, tertiary = 0xFFB8BB26, error = 0xFFFB4934
)

val GruvboxLightColorScheme: ColorScheme = ghosttyLight(
    base = 0xFFFBF1C7, mantle = 0xFFF2E5BC, crust = 0xFFEBDBB2,
    surface0 = 0xFFEBDBB2, surface1 = 0xFFD5C4A1, surface2 = 0xFFBDAE93,
    text = 0xFF282828, subtext = 0xFF3C3836,
    primary = 0xFFAF3A03, secondary = 0xFF905B00, tertiary = 0xFF427B58, error = 0xFF9D0006
)

val TokyoNightColorScheme: ColorScheme = ghosttyDark(
    base = 0xFF1A1B26, mantle = 0xFF16161E, crust = 0xFF101016,
    surface0 = 0xFF24283B, surface1 = 0xFF2F3549, surface2 = 0xFF414868,
    text = 0xFFC0CAF5, subtext = 0xFF9AA5CE,
    primary = 0xFF7AA2F7, secondary = 0xFFBB9AF7, tertiary = 0xFF9ECE6A, error = 0xFFF7768E
)

val TokyoNightStormColorScheme: ColorScheme = ghosttyDark(
    base = 0xFF24283B, mantle = 0xFF1F2335, crust = 0xFF161926,
    surface0 = 0xFF292E42, surface1 = 0xFF3B4261, surface2 = 0xFF545C7E,
    text = 0xFFC0CAF5, subtext = 0xFFA9B1D6,
    primary = 0xFF7AA2F7, secondary = 0xFF7DCFFF, tertiary = 0xFFBB9AF7, error = 0xFFF7768E
)

val RosePineColorScheme: ColorScheme = ghosttyDark(
    base = 0xFF191724, mantle = 0xFF1F1D2E, crust = 0xFF12101B,
    surface0 = 0xFF26233A, surface1 = 0xFF403D52, surface2 = 0xFF524F67,
    text = 0xFFE0DEF4, subtext = 0xFFA6A2BE,
    primary = 0xFFEBBCBA, secondary = 0xFFC4A7E7, tertiary = 0xFF9CCFD8, error = 0xFFEB6F92
)

val KanagawaColorScheme: ColorScheme = ghosttyDark(
    base = 0xFF1F1F28, mantle = 0xFF16161D, crust = 0xFF101016,
    surface0 = 0xFF2A2A37, surface1 = 0xFF363646, surface2 = 0xFF54546D,
    text = 0xFFDCD7BA, subtext = 0xFFC8C093,
    primary = 0xFFE6C384, secondary = 0xFF7E9CD8, tertiary = 0xFF98BB6C, error = 0xFFE82424
)

val NordColorScheme: ColorScheme = ghosttyDark(
    base = 0xFF2E3440, mantle = 0xFF242933, crust = 0xFF1B1F27,
    surface0 = 0xFF3B4252, surface1 = 0xFF434C5E, surface2 = 0xFF4C566A,
    text = 0xFFECEFF4, subtext = 0xFFD8DEE9,
    primary = 0xFF88C0D0, secondary = 0xFF81A1C1, tertiary = 0xFFA3BE8C, error = 0xFFBF616A
)

val EverforestColorScheme: ColorScheme = ghosttyDark(
    base = 0xFF2D353B, mantle = 0xFF232A2E, crust = 0xFF1A2023,
    surface0 = 0xFF343F44, surface1 = 0xFF3D484D, surface2 = 0xFF475258,
    text = 0xFFD3C6AA, subtext = 0xFFB5A88F,
    primary = 0xFFA7C080, secondary = 0xFFE69875, tertiary = 0xFF7FBBB3, error = 0xFFE67E80
)

val DraculaColorScheme: ColorScheme = ghosttyDark(
    base = 0xFF282A36, mantle = 0xFF21222C, crust = 0xFF191A21,
    surface0 = 0xFF343746, surface1 = 0xFF44475A, surface2 = 0xFF565970,
    text = 0xFFF8F8F2, subtext = 0xFFBFCAE0,
    primary = 0xFFBD93F9, secondary = 0xFFFF79C6, tertiary = 0xFF50FA7B, error = 0xFFFF5555
)

val AshMonoColorScheme: ColorScheme = ghosttyDark(
    base = 0xFF131315, mantle = 0xFF0E0E10, crust = 0xFF09090B,
    surface0 = 0xFF1E1E22, surface1 = 0xFF2A2A30, surface2 = 0xFF3B3B44,
    text = 0xFFE4E4E7, subtext = 0xFFA1A1AA,
    primary = 0xFFD4D4D8, secondary = 0xFF8E8E96, tertiary = 0xFFB8B8C0, error = 0xFFD89A9A
)

val CoffeePaperColorScheme: ColorScheme = ghosttyLight(
    base = 0xFFEADFC8, mantle = 0xFFE0D1B4, crust = 0xFFBDA686,
    surface0 = 0xFFE0D1B4, surface1 = 0xFFD4C09C, surface2 = 0xFFC4AC85,
    text = 0xFF2E1F14, subtext = 0xFF4A3323,
    primary = 0xFF6B3F1F, secondary = 0xFF8B5A2B, tertiary = 0xFF56422E, error = 0xFF8C2D19
)

/** Returns the handcrafted terminal / collector [ColorScheme] for [source], or null for dynamic sources. */
fun ghosttyColorScheme(source: ThemeSource): ColorScheme? = when (source) {
    ThemeSource.CATPPUCCIN_MOCHA -> CatppuccinMochaColorScheme
    ThemeSource.CATPPUCCIN_MACCHIATO -> CatppuccinMacchiatoColorScheme
    ThemeSource.CATPPUCCIN_FRAPPE -> CatppuccinFrappeColorScheme
    ThemeSource.CATPPUCCIN_LATTE -> CatppuccinLatteColorScheme
    ThemeSource.GRUVBOX_DARK -> GruvboxDarkColorScheme
    ThemeSource.GRUVBOX_LIGHT -> GruvboxLightColorScheme
    ThemeSource.TOKYO_NIGHT -> TokyoNightColorScheme
    ThemeSource.TOKYO_NIGHT_STORM -> TokyoNightStormColorScheme
    ThemeSource.ROSE_PINE -> RosePineColorScheme
    ThemeSource.KANAGAWA -> KanagawaColorScheme
    ThemeSource.NORD -> NordColorScheme
    ThemeSource.EVERFOREST -> EverforestColorScheme
    ThemeSource.DRACULA -> DraculaColorScheme
    ThemeSource.ASH_MONO -> AshMonoColorScheme
    ThemeSource.COFFEE_PAPER -> CoffeePaperColorScheme
    ThemeSource.ALBUM_ART_ADAPTIVE, ThemeSource.WALLPAPER_DYNAMIC -> null
}

/** 4-swatch preview `[base, surface, accent1, accent2]` for rendering the Ghostty Theme Gallery. */
fun themePreviewSwatches(
    source: ThemeSource,
    artworkSeedColorArgb: Int? = null
): List<Color> {
    val staticScheme = ghosttyColorScheme(source)
    if (staticScheme != null) {
        return listOf(
            staticScheme.background,
            staticScheme.surfaceContainerHigh,
            staticScheme.primary,
            staticScheme.tertiary
        )
    }
    val derived = derivePlatterColorScheme(artworkSeedColorArgb ?: DEFAULT_PLATTER_SEED_ARGB, isDark = true)
    return listOf(derived.background, derived.surfaceContainerHigh, derived.primary, derived.tertiary)
}

/**
 * Algorithmically derives a harmonious, WCAG AA+ [ColorScheme] from any album artwork
 * seed color — purely in Kotlin without Android framework dependencies.
 */
fun derivePlatterColorScheme(seedColorArgb: Int, isDark: Boolean): ColorScheme {
    val raw = argbToHsl(seedColorArgb)
    val isNeutral = raw.s < 0.09f || raw.l < 0.05f || raw.l > 0.96f
    val primaryHue = if (isNeutral) 268f else raw.h
    val primaryChroma = if (isNeutral) 0.28f else raw.s.coerceIn(0.30f, 0.74f)
    val secondaryHue = (primaryHue + 30f) % 360f
    val tertiaryHue = (primaryHue + 158f) % 360f
    val surfaceChroma = if (isNeutral) 0.08f else (raw.s * 0.24f).coerceIn(0.08f, 0.18f)

    return if (isDark) {
        val bg = hslToArgb(primaryHue, surfaceChroma, 0.085f)
        val lowest = hslToArgb(primaryHue, surfaceChroma, 0.055f)
        val low = hslToArgb(primaryHue, surfaceChroma, 0.105f)
        val cont = hslToArgb(primaryHue, surfaceChroma, 0.14f)
        val high = hslToArgb(primaryHue, surfaceChroma, 0.18f)
        val highest = hslToArgb(primaryHue, surfaceChroma, 0.225f)
        val p = ensureContrastArgb(hslToArgb(primaryHue, primaryChroma.coerceIn(0.45f, 0.80f), 0.75f), bg, 5.0)
        val onP = ensureContrastArgb(hslToArgb(primaryHue, 0.40f, 0.12f), p, 5.2)
        val s = ensureContrastArgb(hslToArgb(secondaryHue, (primaryChroma * 0.48f).coerceIn(0.22f, 0.48f), 0.75f), bg, 4.8)
        val onS = ensureContrastArgb(hslToArgb(secondaryHue, 0.30f, 0.12f), s, 5.0)
        val t = ensureContrastArgb(hslToArgb(tertiaryHue, (primaryChroma * 0.56f).coerceIn(0.28f, 0.56f), 0.75f), bg, 4.8)
        val onT = ensureContrastArgb(hslToArgb(tertiaryHue, 0.35f, 0.12f), t, 5.0)
        val onSurf = ensureContrastArgb(hslToArgb(primaryHue, surfaceChroma * 0.6f, 0.92f), highest, 5.0)
        val onSurfVar = ensureContrastArgb(hslToArgb(secondaryHue, surfaceChroma * 0.85f, 0.74f), cont, 4.7)
        darkColorScheme(
            primary = Color(p), onPrimary = Color(onP),
            primaryContainer = Color(high), onPrimaryContainer = Color(ensureContrastArgb(p, high, 4.6)),
            secondary = Color(s), onSecondary = Color(onS),
            secondaryContainer = Color(cont), onSecondaryContainer = Color(onSurf),
            tertiary = Color(t), onTertiary = Color(onT),
            tertiaryContainer = Color(cont), onTertiaryContainer = Color(ensureContrastArgb(t, cont, 4.6)),
            background = Color(bg), onBackground = Color(onSurf),
            surface = Color(bg), onSurface = Color(onSurf),
            surfaceVariant = Color(high), onSurfaceVariant = Color(onSurfVar),
            surfaceContainerLowest = Color(lowest), surfaceContainerLow = Color(low),
            surfaceContainer = Color(cont), surfaceContainerHigh = Color(high), surfaceContainerHighest = Color(highest),
            outline = Color(highest), outlineVariant = Color(high),
            error = Color(0xFFF38BA8), onError = Color(0xFF11111B),
            errorContainer = Color(cont), onErrorContainer = Color(0xFFF38BA8),
            inverseSurface = Color(onSurf), inverseOnSurface = Color(bg), inversePrimary = Color(p),
            scrim = Color(0xFF000000)
        )
    } else {
        val bg = hslToArgb(primaryHue, (surfaceChroma * 0.8f).coerceAtMost(0.16f), 0.955f)
        val low = hslToArgb(primaryHue, surfaceChroma * 0.85f, 0.925f)
        val cont = hslToArgb(primaryHue, surfaceChroma, 0.895f)
        val high = hslToArgb(primaryHue, surfaceChroma * 1.05f, 0.86f)
        val highest = hslToArgb(primaryHue, surfaceChroma * 1.1f, 0.82f)
        val p = ensureContrastArgb(hslToArgb(primaryHue, primaryChroma.coerceIn(0.45f, 0.80f), 0.36f), bg, 5.0)
        val onP = ensureContrastArgb(0xFFFFFFFF.toInt(), p, 5.2)
        val s = ensureContrastArgb(hslToArgb(secondaryHue, (primaryChroma * 0.45f).coerceIn(0.20f, 0.45f), 0.35f), bg, 4.8)
        val t = ensureContrastArgb(hslToArgb(tertiaryHue, (primaryChroma * 0.55f).coerceIn(0.25f, 0.55f), 0.34f), bg, 4.8)
        val onSurf = ensureContrastArgb(hslToArgb(primaryHue, surfaceChroma * 0.7f, 0.14f), highest, 5.2)
        val onSurfVar = ensureContrastArgb(hslToArgb(secondaryHue, surfaceChroma * 0.75f, 0.25f), high, 4.7)
        lightColorScheme(
            primary = Color(p), onPrimary = Color(onP),
            primaryContainer = Color(cont), onPrimaryContainer = Color(ensureContrastArgb(p, cont, 4.7)),
            secondary = Color(s), onSecondary = Color(0xFFFFFFFF),
            secondaryContainer = Color(cont), onSecondaryContainer = Color(onSurf),
            tertiary = Color(t), onTertiary = Color(0xFFFFFFFF),
            tertiaryContainer = Color(cont), onTertiaryContainer = Color(ensureContrastArgb(t, cont, 4.7)),
            background = Color(bg), onBackground = Color(onSurf),
            surface = Color(bg), onSurface = Color(onSurf),
            surfaceVariant = Color(high), onSurfaceVariant = Color(onSurfVar),
            surfaceContainerLowest = Color(0xFFFFFFFF), surfaceContainerLow = Color(low),
            surfaceContainer = Color(cont), surfaceContainerHigh = Color(high), surfaceContainerHighest = Color(highest),
            outline = Color(highest), outlineVariant = Color(cont),
            error = Color(0xFFB3261E), onError = Color(0xFFFFFFFF),
            errorContainer = Color(cont), onErrorContainer = Color(0xFFB3261E),
            inverseSurface = Color(onSurf), inverseOnSurface = Color(bg), inversePrimary = Color(p),
            scrim = Color(0xFF000000)
        )
    }
}

internal fun buildExtendedColors(
    colorScheme: ColorScheme,
    isDark: Boolean
): PlatterExtendedColors = if (isDark) {
    PlatterExtendedColors(
        vinylSpecular = colorScheme.primary.copy(alpha = 0.22f),
        plinthSurface = colorScheme.surfaceContainerLow,
        plinthBevel = colorScheme.outlineVariant,
        plinthShadow = Color(0xFF000000).copy(alpha = 0.58f),
        brassAccent = colorScheme.secondary,
        needleLedActive = colorScheme.primary,
        needleLedIdle = colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
        strobeDot = colorScheme.tertiary,
        hiResContainer = colorScheme.primaryContainer,
        hiResContent = colorScheme.onPrimaryContainer,
        pixelHighlight = Color(0xFFFFFFFF).copy(alpha = 0.16f)
    )
} else {
    PlatterExtendedColors(
        vinylSpecular = Color(0xFFFFFFFF).copy(alpha = 0.28f),
        plinthSurface = colorScheme.surfaceContainerHigh,
        plinthBevel = colorScheme.outline.copy(alpha = 0.45f),
        plinthShadow = Color(0xFF1E1E2E).copy(alpha = 0.22f),
        brassAccent = colorScheme.secondary,
        needleLedActive = colorScheme.primary,
        needleLedIdle = colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
        strobeDot = colorScheme.secondary,
        hiResContainer = colorScheme.primaryContainer,
        hiResContent = colorScheme.onPrimaryContainer,
        pixelHighlight = Color(0xFFFFFFFF).copy(alpha = 0.55f)
    )
}
