package dev.platter.vinyl.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dev.platter.vinyl.model.DarkModePreference
import dev.platter.vinyl.model.EqBand
import dev.platter.vinyl.model.EqPreset
import dev.platter.vinyl.model.EqState
import dev.platter.vinyl.model.PixelStyle
import dev.platter.vinyl.model.PlinthStyle
import dev.platter.vinyl.model.SortCriterion
import dev.platter.vinyl.model.SortDirection
import dev.platter.vinyl.model.SortOption
import dev.platter.vinyl.model.ThemeSource
import dev.platter.vinyl.model.TurntableSettings
import dev.platter.vinyl.model.VinylMaterial
import dev.platter.vinyl.model.defaultEqBands
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.platterPreferencesDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "platter_settings"
)

/**
 * DataStore-backed persistence for [TurntableSettings] and [EqState].
 */
class SettingsStore(private val context: Context) {

    private object Keys {
        val THEME_SOURCE = stringPreferencesKey("theme_source")
        val DARK_MODE = stringPreferencesKey("dark_mode")
        val VINYL_MATERIAL = stringPreferencesKey("vinyl_material")
        val PLINTH_STYLE = stringPreferencesKey("plinth_style")
        val PIXEL_STYLE = stringPreferencesKey("pixel_style")
        val AUTO_FETCH_ARTWORK = booleanPreferencesKey("auto_fetch_missing_artwork")
        val AUTO_FETCH_LYRICS = booleanPreferencesKey("auto_fetch_missing_lyrics")
        val VINYL_CRACKLE_ENABLED = booleanPreferencesKey("vinyl_crackle_enabled")
        val VINYL_CRACKLE_LEVEL = floatPreferencesKey("vinyl_crackle_level")
        val GAPLESS_ENABLED = booleanPreferencesKey("gapless_enabled")
        val CROSSFADE_SECONDS = intPreferencesKey("crossfade_seconds")
        val HAPTICS_ENABLED = booleanPreferencesKey("haptics_enabled")
        val REDUCED_MOTION = booleanPreferencesKey("reduced_motion")
        val SHOW_STROBE_DOTS = booleanPreferencesKey("show_strobe_dots")
        val SHOW_AUDIO_BADGES = booleanPreferencesKey("show_audio_badges")
        val SORT_CRITERION = stringPreferencesKey("sort_criterion")
        val SORT_DIRECTION = stringPreferencesKey("sort_direction")

        val EQ_ENABLED = booleanPreferencesKey("eq_enabled")
        val EQ_PRESET = stringPreferencesKey("eq_preset")
        val EQ_BANDS_DB = stringPreferencesKey("eq_bands_db")
        val EQ_BASS_BOOST = floatPreferencesKey("eq_bass_boost")
    }

    val settingsFlow: Flow<TurntableSettings> =
        context.platterPreferencesDataStore.data.map { prefs ->
            TurntableSettings(
                themeSource = parseThemeSource(prefs[Keys.THEME_SOURCE]),
                darkMode = enumOrDefault(prefs[Keys.DARK_MODE], DarkModePreference.SYSTEM),
                vinylMaterial = enumOrDefault(prefs[Keys.VINYL_MATERIAL], VinylMaterial.CLASSIC_BLACK),
                plinthStyle = enumOrDefault(prefs[Keys.PLINTH_STYLE], PlinthStyle.DYNAMIC_SURFACE),
                pixelStyle = enumOrDefault(prefs[Keys.PIXEL_STYLE], PixelStyle.HI_BIT_64),
                autoFetchMissingArtwork = prefs[Keys.AUTO_FETCH_ARTWORK] ?: true,
                autoFetchMissingLyrics = prefs[Keys.AUTO_FETCH_LYRICS] ?: true,
                vinylCrackleEnabled = prefs[Keys.VINYL_CRACKLE_ENABLED] ?: false,
                vinylCrackleLevel = (prefs[Keys.VINYL_CRACKLE_LEVEL] ?: 0.25f).coerceIn(0f, 1f),
                gaplessEnabled = prefs[Keys.GAPLESS_ENABLED] ?: true,
                crossfadeSeconds = (prefs[Keys.CROSSFADE_SECONDS] ?: 0).coerceIn(0, 12),
                hapticsEnabled = prefs[Keys.HAPTICS_ENABLED] ?: true,
                reducedMotion = prefs[Keys.REDUCED_MOTION] ?: false,
                showStrobeDots = prefs[Keys.SHOW_STROBE_DOTS] ?: true,
                showAudioBadges = prefs[Keys.SHOW_AUDIO_BADGES] ?: true,
                sortOption = SortOption(
                    criterion = enumOrDefault(prefs[Keys.SORT_CRITERION], SortCriterion.DATE_ADDED),
                    direction = enumOrDefault(prefs[Keys.SORT_DIRECTION], SortDirection.DESCENDING)
                )
            )
        }

    val eqStateFlow: Flow<EqState> =
        context.platterPreferencesDataStore.data.map { prefs ->
            val preset = enumOrDefault(prefs[Keys.EQ_PRESET], EqPreset.VINYL_WARMTH)
            val defaultBands = defaultEqBands(preset)
            val parsedGains = prefs[Keys.EQ_BANDS_DB]
                ?.split(",")
                ?.mapNotNull { it.trim().toFloatOrNull() }
            val bands: List<EqBand> = if (parsedGains != null && parsedGains.size == defaultBands.size) {
                defaultBands.mapIndexed { idx, band ->
                    band.copy(levelDb = parsedGains[idx].coerceIn(-12f, 12f))
                }
            } else {
                defaultBands
            }
            EqState(
                enabled = prefs[Keys.EQ_ENABLED] ?: false,
                preset = preset,
                bands = bands,
                bassBoostStrength = (prefs[Keys.EQ_BASS_BOOST] ?: 0f).coerceIn(0f, 1f)
            )
        }

    suspend fun saveSettings(settings: TurntableSettings) {
        context.platterPreferencesDataStore.edit { prefs ->
            prefs[Keys.THEME_SOURCE] = settings.themeSource.name
            prefs[Keys.DARK_MODE] = settings.darkMode.name
            prefs[Keys.VINYL_MATERIAL] = settings.vinylMaterial.name
            prefs[Keys.PLINTH_STYLE] = settings.plinthStyle.name
            prefs[Keys.PIXEL_STYLE] = settings.pixelStyle.name
            prefs[Keys.AUTO_FETCH_ARTWORK] = settings.autoFetchMissingArtwork
            prefs[Keys.AUTO_FETCH_LYRICS] = settings.autoFetchMissingLyrics
            prefs[Keys.VINYL_CRACKLE_ENABLED] = settings.vinylCrackleEnabled
            prefs[Keys.VINYL_CRACKLE_LEVEL] = settings.vinylCrackleLevel.coerceIn(0f, 1f)
            prefs[Keys.GAPLESS_ENABLED] = settings.gaplessEnabled
            prefs[Keys.CROSSFADE_SECONDS] = settings.crossfadeSeconds.coerceIn(0, 12)
            prefs[Keys.HAPTICS_ENABLED] = settings.hapticsEnabled
            prefs[Keys.REDUCED_MOTION] = settings.reducedMotion
            prefs[Keys.SHOW_STROBE_DOTS] = settings.showStrobeDots
            prefs[Keys.SHOW_AUDIO_BADGES] = settings.showAudioBadges
            prefs[Keys.SORT_CRITERION] = settings.sortOption.criterion.name
            prefs[Keys.SORT_DIRECTION] = settings.sortOption.direction.name
        }
    }

    suspend fun saveEqState(eqState: EqState) {
        context.platterPreferencesDataStore.edit { prefs ->
            prefs[Keys.EQ_ENABLED] = eqState.enabled
            prefs[Keys.EQ_PRESET] = eqState.preset.name
            prefs[Keys.EQ_BANDS_DB] = eqState.bands
                .sortedBy { it.index }
                .joinToString(",") { it.levelDb.coerceIn(-12f, 12f).toString() }
            prefs[Keys.EQ_BASS_BOOST] = eqState.bassBoostStrength.coerceIn(0f, 1f)
        }
    }

    private fun parseThemeSource(raw: String?): ThemeSource {
        if (raw.isNullOrBlank()) return ThemeSource.CATPPUCCIN_MOCHA
        return when (raw) {
            "WARM_WALNUT" -> ThemeSource.GRUVBOX_DARK
            "OBSIDIAN_VINYL" -> ThemeSource.CATPPUCCIN_MOCHA
            "CREAM_PRESSING" -> ThemeSource.GRUVBOX_LIGHT
            else -> runCatching { ThemeSource.valueOf(raw) }.getOrDefault(ThemeSource.CATPPUCCIN_MOCHA)
        }
    }

    private inline fun <reified T : Enum<T>> enumOrDefault(raw: String?, fallback: T): T {
        if (raw.isNullOrBlank()) return fallback
        return runCatching { enumValueOf<T>(raw) }.getOrDefault(fallback)
    }
}
