package dev.platter.vinyl.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.net.Uri
import android.os.Build
import android.util.Size
import android.widget.RemoteViews
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.toArgb
import dev.platter.vinyl.MainActivity
import dev.platter.vinyl.R
import dev.platter.vinyl.model.DarkModePreference
import dev.platter.vinyl.model.PixelStyle
import dev.platter.vinyl.model.ThemeSource
import dev.platter.vinyl.model.Track
import dev.platter.vinyl.model.TurntableSettings
import dev.platter.vinyl.model.VinylMaterial
import dev.platter.vinyl.ui.theme.DEFAULT_PLATTER_SEED_ARGB
import dev.platter.vinyl.ui.theme.derivePlatterColorScheme
import dev.platter.vinyl.ui.theme.ghosttyColorScheme
import dev.platter.vinyl.ui.turntable.PixelArtEngine
import kotlin.math.hypot

data class WidgetPalette(
    val bgArgb: Int,
    val bevelArgb: Int,
    val highlightArgb: Int,
    val shadowArgb: Int,
    val textArgb: Int,
    val subtextArgb: Int,
    val accentArgb: Int,
    val accentTextArgb: Int,
    val tertiaryArgb: Int
)

data class WidgetSnapshot(
    val hasTrack: Boolean = false,
    val trackId: Long = 0L,
    val albumId: Long = 0L,
    val title: String = "Drop the Needle",
    val artist: String = "Tap to spin local crates",
    val artUri: String? = null,
    val isPlaying: Boolean = false,
    val seedColorArgb: Int = DEFAULT_PLATTER_SEED_ARGB,
    val themeSource: ThemeSource = ThemeSource.CATPPUCCIN_MOCHA,
    val darkMode: DarkModePreference = DarkModePreference.DARK,
    val vinylMaterial: VinylMaterial = VinylMaterial.CLASSIC_BLACK,
    val pixelStyle: PixelStyle = PixelStyle.HI_BIT_64
)

/**
 * Renders compact, theme-matched fine-grained pixel-art `RemoteViews` bitmaps for Platter's
 * home screen widget and persists the latest state snapshot in `SharedPreferences`.
 */
object PlatterWidgetUpdater {

    private const val PREFS_NAME = "platter_widget_state"
    private const val KEY_HAS_TRACK = "has_track"
    private const val KEY_TRACK_ID = "track_id"
    private const val KEY_ALBUM_ID = "album_id"
    private const val KEY_TITLE = "title"
    private const val KEY_ARTIST = "artist"
    private const val KEY_ART_URI = "art_uri"
    private const val KEY_IS_PLAYING = "is_playing"
    private const val KEY_SEED_COLOR = "seed_color"
    private const val KEY_THEME_SOURCE = "theme_source"
    private const val KEY_DARK_MODE = "dark_mode"
    private const val KEY_VINYL_MATERIAL = "vinyl_material"
    private const val KEY_PIXEL_STYLE = "pixel_style"

    private const val BG_WIDTH_PX = 320
    private const val BG_HEIGHT_PX = 136
    private const val DISC_SIZE_PX = 128
    private const val ICON_SIZE_PX = 48

    private val BAYER_4X4 = intArrayOf(
        0, 8, 2, 10,
        12, 4, 14, 6,
        3, 11, 1, 9,
        15, 7, 13, 5
    )

    internal enum class TransportIcon { PREV, PLAY, PAUSE, NEXT }

    internal fun formatWidgetStatus(isPlaying: Boolean, hasTrack: Boolean): String = when {
        !hasTrack -> "PLATTER · READY"
        isPlaying -> "NOW SPINNING"
        else -> "PLATTER · PAUSED"
    }

    internal fun resolveWidgetColors(
        themeSource: ThemeSource,
        seedColorArgb: Int = DEFAULT_PLATTER_SEED_ARGB,
        darkMode: DarkModePreference = DarkModePreference.DARK
    ): WidgetPalette {
        val isDark = themeSource.forcedDark ?: (darkMode != DarkModePreference.LIGHT)
        val scheme = ghosttyColorScheme(themeSource)
            ?: derivePlatterColorScheme(seedColorArgb, isDark = isDark)
        val bg = scheme.surfaceContainerLow.toArgb()
        val bevel = scheme.outline.toArgb()
        val highlight = if (isDark) blendArgb(bg, 0xFFFFFFFF.toInt(), 0.16f) else blendArgb(bg, 0xFFFFFFFF.toInt(), 0.55f)
        val shadow = if (isDark) 0xFF09090D.toInt() else blendArgb(bg, 0xFF1E1E2E.toInt(), 0.25f)
        return WidgetPalette(
            bgArgb = bg,
            bevelArgb = bevel,
            highlightArgb = highlight,
            shadowArgb = shadow,
            textArgb = scheme.onSurface.toArgb(),
            subtextArgb = scheme.onSurfaceVariant.toArgb(),
            accentArgb = scheme.primary.toArgb(),
            accentTextArgb = scheme.onPrimary.toArgb(),
            tertiaryArgb = scheme.tertiary.toArgb()
        )
    }

    fun saveAndUpdate(
        context: Context,
        track: Track?,
        isPlaying: Boolean,
        seedColorArgb: Int?,
        settings: TurntableSettings
    ) {
        val snapshot = WidgetSnapshot(
            hasTrack = track != null,
            trackId = track?.id ?: 0L,
            albumId = track?.albumId ?: 0L,
            title = track?.title ?: "Drop the Needle",
            artist = track?.artist ?: "Tap to spin local crates",
            artUri = track?.displayArtUri,
            isPlaying = isPlaying && track != null,
            seedColorArgb = seedColorArgb ?: DEFAULT_PLATTER_SEED_ARGB,
            themeSource = settings.themeSource,
            darkMode = settings.darkMode,
            vinylMaterial = settings.vinylMaterial,
            pixelStyle = settings.pixelStyle
        )
        saveSnapshot(context, snapshot)
        updateAllWidgets(context, snapshot)
    }

    fun updatePlaybackStateFromService(
        context: Context,
        title: String?,
        artist: String?,
        artUri: String?,
        isPlaying: Boolean
    ) {
        val current = loadSnapshot(context)
        val updated = current.copy(
            hasTrack = !title.isNullOrBlank() || current.hasTrack,
            title = title?.takeIf { it.isNotBlank() } ?: current.title,
            artist = artist?.takeIf { it.isNotBlank() } ?: current.artist,
            artUri = artUri ?: current.artUri,
            isPlaying = isPlaying
        )
        saveSnapshot(context, updated)
        updateAllWidgets(context, updated)
    }

    fun updateAllWidgets(context: Context, snapshot: WidgetSnapshot = loadSnapshot(context)) {
        val appContext = context.applicationContext
        val manager = AppWidgetManager.getInstance(appContext)
        val widgetIds = manager.getAppWidgetIds(
            ComponentName(appContext, PlatterWidgetProvider::class.java)
        )
        if (widgetIds.isEmpty()) return

        val palette = resolveWidgetColors(
            themeSource = snapshot.themeSource,
            seedColorArgb = snapshot.seedColorArgb,
            darkMode = snapshot.darkMode
        )

        val views = RemoteViews(appContext.packageName, R.layout.widget_platter_turntable)
        views.setTextViewText(R.id.widget_status, formatWidgetStatus(snapshot.isPlaying, snapshot.hasTrack))
        views.setTextColor(R.id.widget_status, palette.accentArgb)
        views.setTextViewText(R.id.widget_title, snapshot.title)
        views.setTextColor(R.id.widget_title, palette.textArgb)
        views.setTextViewText(R.id.widget_artist, snapshot.artist)
        views.setTextColor(R.id.widget_artist, palette.subtextArgb)

        // Compact nearest-neighbor pixel bitmaps (fast Binder IPC payload).
        views.setImageViewBitmap(R.id.widget_bg, renderWidgetBackground(palette))
        views.setImageViewBitmap(
            R.id.widget_vinyl_art,
            renderWidgetVinylDisc(appContext, snapshot, palette)
        )

        views.setImageViewBitmap(
            R.id.widget_btn_prev,
            renderTransportIconBitmap(TransportIcon.PREV, palette.textArgb, fillBgArgb = null, borderArgb = null)
        )
        views.setImageViewBitmap(
            R.id.widget_btn_play_pause,
            renderTransportIconBitmap(
                icon = if (snapshot.isPlaying) TransportIcon.PAUSE else TransportIcon.PLAY,
                tintArgb = palette.accentTextArgb,
                fillBgArgb = palette.accentArgb,
                borderArgb = palette.highlightArgb
            )
        )
        views.setImageViewBitmap(
            R.id.widget_btn_next,
            renderTransportIconBitmap(TransportIcon.NEXT, palette.textArgb, fillBgArgb = null, borderArgb = null)
        )

        // Open MainActivity when tapping widget body or vinyl disc.
        val launchIntent = Intent(appContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openAppPendingIntent = PendingIntent.getActivity(
            appContext,
            100,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        views.setOnClickPendingIntent(R.id.widget_root, openAppPendingIntent)
        views.setOnClickPendingIntent(R.id.widget_vinyl_art, openAppPendingIntent)

        // Explicit transport broadcast intents.
        views.setOnClickPendingIntent(
            R.id.widget_btn_prev,
            buildActionPendingIntent(appContext, PlatterWidgetProvider.ACTION_PREV, 101)
        )
        views.setOnClickPendingIntent(
            R.id.widget_btn_play_pause,
            buildActionPendingIntent(appContext, PlatterWidgetProvider.ACTION_PLAY_PAUSE, 102)
        )
        views.setOnClickPendingIntent(
            R.id.widget_btn_next,
            buildActionPendingIntent(appContext, PlatterWidgetProvider.ACTION_NEXT, 103)
        )

        manager.updateAppWidget(widgetIds, views)
    }

    private fun buildActionPendingIntent(context: Context, action: String, requestCode: Int): PendingIntent {
        val intent = Intent(context, PlatterWidgetProvider::class.java).apply {
            this.action = action
        }
        return PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun saveSnapshot(context: Context, snapshot: WidgetSnapshot) {
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_HAS_TRACK, snapshot.hasTrack)
            .putLong(KEY_TRACK_ID, snapshot.trackId)
            .putLong(KEY_ALBUM_ID, snapshot.albumId)
            .putString(KEY_TITLE, snapshot.title)
            .putString(KEY_ARTIST, snapshot.artist)
            .putString(KEY_ART_URI, snapshot.artUri)
            .putBoolean(KEY_IS_PLAYING, snapshot.isPlaying)
            .putInt(KEY_SEED_COLOR, snapshot.seedColorArgb)
            .putString(KEY_THEME_SOURCE, snapshot.themeSource.name)
            .putString(KEY_DARK_MODE, snapshot.darkMode.name)
            .putString(KEY_VINYL_MATERIAL, snapshot.vinylMaterial.name)
            .putString(KEY_PIXEL_STYLE, snapshot.pixelStyle.name)
            .apply()
    }

    fun loadSnapshot(context: Context): WidgetSnapshot {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val themeSource = runCatching {
            ThemeSource.valueOf(prefs.getString(KEY_THEME_SOURCE, ThemeSource.CATPPUCCIN_MOCHA.name).orEmpty())
        }.getOrDefault(ThemeSource.CATPPUCCIN_MOCHA)
        val darkMode = runCatching {
            DarkModePreference.valueOf(prefs.getString(KEY_DARK_MODE, DarkModePreference.DARK.name).orEmpty())
        }.getOrDefault(DarkModePreference.DARK)
        val material = runCatching {
            VinylMaterial.valueOf(prefs.getString(KEY_VINYL_MATERIAL, VinylMaterial.CLASSIC_BLACK.name).orEmpty())
        }.getOrDefault(VinylMaterial.CLASSIC_BLACK)
        val pixelStyle = runCatching {
            PixelStyle.valueOf(prefs.getString(KEY_PIXEL_STYLE, PixelStyle.HI_BIT_64.name).orEmpty())
        }.getOrDefault(PixelStyle.HI_BIT_64)

        return WidgetSnapshot(
            hasTrack = prefs.getBoolean(KEY_HAS_TRACK, false),
            trackId = prefs.getLong(KEY_TRACK_ID, 0L),
            albumId = prefs.getLong(KEY_ALBUM_ID, 0L),
            title = prefs.getString(KEY_TITLE, "Drop the Needle") ?: "Drop the Needle",
            artist = prefs.getString(KEY_ARTIST, "Tap to spin local crates") ?: "Tap to spin local crates",
            artUri = prefs.getString(KEY_ART_URI, null),
            isPlaying = prefs.getBoolean(KEY_IS_PLAYING, false),
            seedColorArgb = prefs.getInt(KEY_SEED_COLOR, DEFAULT_PLATTER_SEED_ARGB),
            themeSource = themeSource,
            darkMode = darkMode,
            vinylMaterial = material,
            pixelStyle = pixelStyle
        )
    }

    private fun renderWidgetBackground(palette: WidgetPalette): Bitmap {
        val w = BG_WIDTH_PX
        val h = BG_HEIGHT_PX
        val pixels = IntArray(w * h)
        val step = 4
        val corner = 12
        val border = 3

        for (y in 0 until h) {
            for (x in 0 until w) {
                val dx = minOf(x, w - 1 - x)
                val dy = minOf(y, h - 1 - y)
                val qx = (dx / step) * step
                val qy = (dy / step) * step
                if (qx + qy < corner) {
                    pixels[y * w + x] = 0
                    continue
                }
                val isOuterEdge = dx < border || dy < border || (qx + qy < corner + step)
                val isTopOrLeftInner = !isOuterEdge && (y in border until (border + 2) || x in border until (border + 2))
                val isBottomOrRightInner = !isOuterEdge && (y >= h - border - 2 || x >= w - border - 2)
                pixels[y * w + x] = when {
                    isOuterEdge -> palette.bevelArgb
                    isTopOrLeftInner -> palette.highlightArgb
                    isBottomOrRightInner -> palette.shadowArgb
                    else -> {
                        val bayer = BAYER_4X4[((y / 2) and 3) * 4 + ((x / 2) and 3)]
                        val ditherMix = if (bayer > 11) 0.045f else 0f
                        if (ditherMix > 0f) blendArgb(palette.bgArgb, palette.accentArgb, ditherMix) else palette.bgArgb
                    }
                }
            }
        }
        // Subtle tiny pixel pilot LED at top-right corner of the chassis.
        for (py in 14 until 20) {
            for (px in (w - 22) until (w - 16)) {
                pixels[py * w + px] = palette.accentArgb
            }
        }

        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        bmp.setPixels(pixels, 0, w, 0, 0, w, h)
        return bmp
    }

    private fun renderWidgetVinylDisc(
        context: Context,
        snapshot: WidgetSnapshot,
        palette: WidgetPalette
    ): Bitmap {
        val discImg = PixelArtEngine.getOrGenerateVinylDiscBitmap(
            material = snapshot.vinylMaterial,
            primaryColorArgb = palette.accentArgb,
            tertiaryColorArgb = palette.tertiaryArgb,
            seed = snapshot.albumId.takeIf { it != 0L } ?: snapshot.trackId,
            showStrobeDots = true,
            strobeDotArgb = palette.tertiaryArgb,
            gridSize = DISC_SIZE_PX
        )
        val out = discImg.asAndroidBitmap().copy(Bitmap.Config.ARGB_8888, true)
        val canvas = Canvas(out)
        val nearestPaint = Paint().apply {
            isFilterBitmap = false
            isAntiAlias = false
        }

        val labelSize = 48
        val labelOffset = (DISC_SIZE_PX - labelSize) / 2
        val labelGrid = when (snapshot.pixelStyle) {
            PixelStyle.CRISP_48 -> 28
            PixelStyle.HI_BIT_64 -> 36
            PixelStyle.ULTRA_96 -> 44
            PixelStyle.ORIGINAL_SMOOTH -> 48
        }
        val decodedCover = loadSmallLocalBitmap(context, snapshot.artUri)
        val labelBmp = if (decodedCover != null) {
            try {
                PixelArtEngine.pixelizeBitmap(
                    source = decodedCover,
                    gridSize = labelGrid,
                    paletteDither = snapshot.pixelStyle != PixelStyle.ORIGINAL_SMOOTH,
                    circularMask = true
                ).asAndroidBitmap()
            } finally {
                decodedCover.recycle()
            }
        } else {
            PixelArtEngine.generateFallbackArtworkBitmap(
                seed = snapshot.albumId.takeIf { it != 0L } ?: snapshot.trackId,
                title = snapshot.title,
                subtitle = snapshot.artist,
                primaryColorArgb = palette.accentArgb,
                secondaryColorArgb = palette.tertiaryArgb,
                gridSize = labelGrid,
                circularLabel = true,
                rpmLabel = "33"
            ).asAndroidBitmap()
        }

        canvas.drawBitmap(
            labelBmp,
            Rect(0, 0, labelBmp.width, labelBmp.height),
            Rect(labelOffset, labelOffset, labelOffset + labelSize, labelOffset + labelSize),
            nearestPaint
        )

        // Crisp machined metallic spindle cap at center.
        val cx = DISC_SIZE_PX / 2f
        val cy = DISC_SIZE_PX / 2f
        for (y in (DISC_SIZE_PX / 2 - 4)..(DISC_SIZE_PX / 2 + 4)) {
            for (x in (DISC_SIZE_PX / 2 - 4)..(DISC_SIZE_PX / 2 + 4)) {
                val dist = hypot(x - cx, y - cy)
                if (dist <= 3.6f) {
                    out.setPixel(x, y, if (dist <= 1.8f) palette.shadowArgb else palette.highlightArgb)
                }
            }
        }
        return out
    }

    private fun loadSmallLocalBitmap(context: Context, artUri: String?): Bitmap? {
        if (artUri.isNullOrBlank()) return null
        return try {
            when {
                artUri.startsWith("file://") || artUri.startsWith("/") -> {
                    val path = artUri.removePrefix("file://")
                    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    BitmapFactory.decodeFile(path, bounds)
                    var sample = 1
                    while (bounds.outWidth / sample > 192 || bounds.outHeight / sample > 192) {
                        sample *= 2
                    }
                    BitmapFactory.decodeFile(path, BitmapFactory.Options().apply { inSampleSize = sample })
                }
                else -> {
                    val uri = Uri.parse(artUri)
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        context.contentResolver.loadThumbnail(uri, Size(96, 96), null)
                    } else {
                        context.contentResolver.openInputStream(uri)?.use { stream ->
                            BitmapFactory.decodeStream(stream)
                        }
                    }
                }
            }
        } catch (_: Exception) {
            null
        }
    }

    internal fun transportIconMask(icon: TransportIcon): Array<String> = when (icon) {
        TransportIcon.PLAY -> arrayOf(
            "................",
            "...##...........",
            "...####.........",
            "...######.......",
            "...########.....",
            "...##########...",
            "...###########..",
            "...############.",
            "...############.",
            "...###########..",
            "...##########...",
            "...########.....",
            "...######.......",
            "...####.........",
            "...##...........",
            "................"
        )
        TransportIcon.PAUSE -> arrayOf(
            "................",
            "...####..####...",
            "...####..####...",
            "...####..####...",
            "...####..####...",
            "...####..####...",
            "...####..####...",
            "...####..####...",
            "...####..####...",
            "...####..####...",
            "...####..####...",
            "...####..####...",
            "...####..####...",
            "...####..####...",
            "...####..####...",
            "................"
        )
        TransportIcon.PREV -> arrayOf(
            "................",
            "..##........##..",
            "..##......####..",
            "..##....######..",
            "..##..########..",
            "..##.#########..",
            "..############..",
            "..############..",
            "..############..",
            "..############..",
            "..##.#########..",
            "..##..########..",
            "..##....######..",
            "..##......####..",
            "..##........##..",
            "................"
        )
        TransportIcon.NEXT -> arrayOf(
            "................",
            "..##........##..",
            "..####......##..",
            "..######....##..",
            "..########..##..",
            "..#########.##..",
            "..############..",
            "..############..",
            "..############..",
            "..############..",
            "..#########.##..",
            "..########..##..",
            "..######....##..",
            "..####......##..",
            "..##........##..",
            "................"
        )
    }

    private fun renderTransportIconBitmap(
        icon: TransportIcon,
        tintArgb: Int,
        fillBgArgb: Int?,
        borderArgb: Int?
    ): Bitmap {
        val size = ICON_SIZE_PX
        val pixels = IntArray(size * size)

        if (fillBgArgb != null) {
            for (y in 0 until size) {
                for (x in 0 until size) {
                    val dx = minOf(x, size - 1 - x)
                    val dy = minOf(y, size - 1 - y)
                    if (dx + dy < 6) continue
                    pixels[y * size + x] =
                        if (borderArgb != null && (dx < 2 || dy < 2 || dx + dy < 8)) borderArgb else fillBgArgb
                }
            }
        }

        val mask = transportIconMask(icon)
        val iconScale = 2
        val drawSpan = 16 * iconScale
        val offset = (size - drawSpan) / 2

        for (my in 0 until 16) {
            val row = mask[my]
            for (mx in 0 until 16) {
                if (row[mx] == '#') {
                    val baseY = offset + my * iconScale
                    val baseX = offset + mx * iconScale
                    for (sy in 0 until iconScale) {
                        for (sx in 0 until iconScale) {
                            pixels[(baseY + sy) * size + (baseX + sx)] = tintArgb
                        }
                    }
                }
            }
        }

        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        bmp.setPixels(pixels, 0, size, 0, 0, size, size)
        return bmp
    }

    private fun blendArgb(bg: Int, fg: Int, factor: Float): Int {
        val t = factor.coerceIn(0f, 1f)
        val inv = 1f - t
        val r = (((bg ushr 16) and 0xFF) * inv + ((fg ushr 16) and 0xFF) * t).toInt().coerceIn(0, 255)
        val g = (((bg ushr 8) and 0xFF) * inv + ((fg ushr 8) and 0xFF) * t).toInt().coerceIn(0, 255)
        val b = ((bg and 0xFF) * inv + (fg and 0xFF) * t).toInt().coerceIn(0, 255)
        return (0xFF shl 24) or (r shl 16) or (g shl 8) or b
    }
}
