package dev.platter.vinyl.ui.theme

import android.os.Build
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import dev.platter.vinyl.model.DarkModePreference
import dev.platter.vinyl.model.PixelStyle
import dev.platter.vinyl.model.ThemeSource
import dev.platter.vinyl.model.TurntableSettings

val LocalPlatterExtendedColors = staticCompositionLocalOf {
    buildExtendedColors(CatppuccinMochaColorScheme, isDark = true)
}

val LocalPlatterPixelStyle = staticCompositionLocalOf { PixelStyle.HI_BIT_64 }

val LocalPlatterIsDark = staticCompositionLocalOf { true }

object PlatterTheme {
    val extendedColors: PlatterExtendedColors
        @Composable
        @ReadOnlyComposable
        get() = LocalPlatterExtendedColors.current

    val pixelStyle: PixelStyle
        @Composable
        @ReadOnlyComposable
        get() = LocalPlatterPixelStyle.current

    val isDark: Boolean
        @Composable
        @ReadOnlyComposable
        get() = LocalPlatterIsDark.current
}

/**
 * Root fine-grained pixel theme for Platter powered by iconic **Ghostty Terminal palettes**
 * (Catppuccin Mocha/Macchiato/Frappé/Latte, Gruvbox Dark/Light, Tokyo Night/Storm,
 * Rosé Pine, Kanagawa, Nord, Everforest, Dracula) plus optional Album Art Adaptive &
 * Android 12+ Wallpaper Dynamic modes!
 */
@Composable
fun PlatterTheme(
    settings: TurntableSettings = TurntableSettings(),
    artworkSeedColorArgb: Int? = null,
    content: @Composable () -> Unit
) {
    val systemDark = isSystemInDarkTheme()
    val isDark = settings.themeSource.forcedDark ?: when (settings.darkMode) {
        DarkModePreference.SYSTEM -> systemDark
        DarkModePreference.DARK -> true
        DarkModePreference.LIGHT -> false
    }

    val context = LocalContext.current
    val targetScheme = ghosttyColorScheme(settings.themeSource) ?: when (settings.themeSource) {
        ThemeSource.ALBUM_ART_ADAPTIVE -> derivePlatterColorScheme(
            seedColorArgb = artworkSeedColorArgb ?: DEFAULT_PLATTER_SEED_ARGB,
            isDark = isDark
        )
        ThemeSource.WALLPAPER_DYNAMIC -> {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                if (isDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
            } else {
                if (isDark) CatppuccinMochaColorScheme else CatppuccinLatteColorScheme
            }
        }
        else -> if (isDark) CatppuccinMochaColorScheme else CatppuccinLatteColorScheme
    }

    val transitionMs = if (settings.reducedMotion) 0 else 480
    val animatedScheme = animatePlatterColorScheme(targetScheme, transitionMs)
    val extendedColors = remember(animatedScheme, isDark) {
        buildExtendedColors(animatedScheme, isDark)
    }

    CompositionLocalProvider(
        LocalPlatterExtendedColors provides extendedColors,
        LocalPlatterPixelStyle provides settings.pixelStyle,
        LocalPlatterIsDark provides isDark
    ) {
        MaterialTheme(
            colorScheme = animatedScheme,
            typography = PlatterTypography,
            shapes = PlatterShapes,
            content = content
        )
    }
}

@Composable
private fun animatePlatterColorScheme(target: ColorScheme, durationMs: Int): ColorScheme {
    val spec = tween<Color>(durationMillis = durationMs)
    return target.copy(
        primary = animateColorAsState(target.primary, spec, label = "primary").value,
        onPrimary = animateColorAsState(target.onPrimary, spec, label = "onPrimary").value,
        primaryContainer = animateColorAsState(target.primaryContainer, spec, label = "primaryContainer").value,
        onPrimaryContainer = animateColorAsState(target.onPrimaryContainer, spec, label = "onPrimaryContainer").value,
        secondary = animateColorAsState(target.secondary, spec, label = "secondary").value,
        onSecondary = animateColorAsState(target.onSecondary, spec, label = "onSecondary").value,
        secondaryContainer = animateColorAsState(target.secondaryContainer, spec, label = "secondaryContainer").value,
        onSecondaryContainer = animateColorAsState(target.onSecondaryContainer, spec, label = "onSecondaryContainer").value,
        tertiary = animateColorAsState(target.tertiary, spec, label = "tertiary").value,
        onTertiary = animateColorAsState(target.onTertiary, spec, label = "onTertiary").value,
        tertiaryContainer = animateColorAsState(target.tertiaryContainer, spec, label = "tertiaryContainer").value,
        onTertiaryContainer = animateColorAsState(target.onTertiaryContainer, spec, label = "onTertiaryContainer").value,
        background = animateColorAsState(target.background, spec, label = "background").value,
        onBackground = animateColorAsState(target.onBackground, spec, label = "onBackground").value,
        surface = animateColorAsState(target.surface, spec, label = "surface").value,
        onSurface = animateColorAsState(target.onSurface, spec, label = "onSurface").value,
        surfaceVariant = animateColorAsState(target.surfaceVariant, spec, label = "surfaceVariant").value,
        onSurfaceVariant = animateColorAsState(target.onSurfaceVariant, spec, label = "onSurfaceVariant").value,
        surfaceContainerLowest = animateColorAsState(target.surfaceContainerLowest, spec, label = "surfaceContainerLowest").value,
        surfaceContainerLow = animateColorAsState(target.surfaceContainerLow, spec, label = "surfaceContainerLow").value,
        surfaceContainer = animateColorAsState(target.surfaceContainer, spec, label = "surfaceContainer").value,
        surfaceContainerHigh = animateColorAsState(target.surfaceContainerHigh, spec, label = "surfaceContainerHigh").value,
        surfaceContainerHighest = animateColorAsState(target.surfaceContainerHighest, spec, label = "surfaceContainerHighest").value,
        outline = animateColorAsState(target.outline, spec, label = "outline").value,
        outlineVariant = animateColorAsState(target.outlineVariant, spec, label = "outlineVariant").value
    )
}
