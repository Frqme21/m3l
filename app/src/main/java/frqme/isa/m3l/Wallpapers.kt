package frqme.isa.m3l

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color as AndroidColor
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import java.io.File
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

internal enum class WallpaperKind { Gradient, Photo }

/** A wallpaper the user picked or removed, independent of the theme it generates. */
internal data class HomeWallpaper(
    val id: String,
    val name: String,
    val kind: WallpaperKind,
    val theme: WallpaperTheme,
    val path: String? = null,
)

internal const val WallpaperSlotCount = 4

private const val WALLPAPER_PREFS = "m3l_settings"
private const val KEY_WALLPAPERS = "wallpapers"
private const val KEY_WALLPAPER_SLOTS = "wallpaper_slots"
private const val KEY_SELECTED_WALLPAPER = "wallpaper_selected"

internal val DefaultWallpaper = HomeWallpaper(
    id = "midnight",
    name = "Midnight",
    kind = WallpaperKind.Gradient,
    theme = WallpaperTheme(
        name = "Midnight",
        base = listOf(
            Color(0xFF070B18),
            Color(0xFF141C33),
            Color(0xFF2B2A50),
        ),
        glows = emptyList(),
        containerColor = Color(0xFFE8DEF8),
        rowColor = Color(0xFFF6EDFF),
        inkColor = Color(0xFF1E1B2E),
        accentColor = Color(0xFF6750A4),
    ),
)

internal fun defaultWallpapers(): List<HomeWallpaper> = listOf(DefaultWallpaper)

private fun prefs(context: Context) =
    context.getSharedPreferences(WALLPAPER_PREFS, Context.MODE_PRIVATE)

private fun HomeWallpaper.toJson(): String = JSONObject().apply {
    put("id", id)
    put("name", name)
    put("kind", kind.name)
    put("path", path ?: "")
    put("base", JSONArray(theme.base.map { it.toArgbInt() }))
    put("container", theme.containerColor.toArgbInt())
    put("row", theme.rowColor.toArgbInt())
    put("ink", theme.inkColor.toArgbInt())
    put("accent", theme.accentColor.toArgbInt())
}.toString()

private fun Color.toArgbInt(): Int = android.graphics.Color.argb(
    (alpha * 255).toInt(),
    (red * 255).toInt(),
    (green * 255).toInt(),
    (blue * 255).toInt(),
)

private fun wallpaperFromJson(raw: String): HomeWallpaper? = runCatching {
    val json = JSONObject(raw)
    val id = json.getString("id")
    val name = json.getString("name")
    val kind = WallpaperKind.valueOf(json.getString("kind"))
    val baseJson = json.getJSONArray("base")
    val base = buildList {
        for (index in 0 until baseJson.length()) add(Color(baseJson.getInt(index)))
    }
    val path = json.optString("path").takeIf { it.isNotBlank() }
    val theme = WallpaperTheme(
        name = name,
        base = base.ifEmpty { DefaultWallpaper.theme.base },
        glows = emptyList(),
        containerColor = Color(json.getInt("container")),
        rowColor = Color(json.getInt("row")),
        inkColor = Color(json.getInt("ink")),
        accentColor = Color(json.getInt("accent")),
    )
    HomeWallpaper(id = id, name = name, kind = kind, theme = theme, path = path)
}.getOrNull()

internal fun loadWallpapers(context: Context): List<HomeWallpaper> {
    val raw = prefs(context).getString(KEY_WALLPAPERS, null) ?: return defaultWallpapers()
    val list = runCatching {
        val array = JSONArray(raw)
        buildList {
            for (index in 0 until array.length()) {
                wallpaperFromJson(array.getString(index))?.let(::add)
            }
        }
    }.getOrDefault(emptyList())
    return list.ifEmpty { defaultWallpapers() }.map(::refreshPhotoPalette)
}

/** Photos are re-sampled on load so palette fixes apply to saved wallpapers too. */
private fun refreshPhotoPalette(wallpaper: HomeWallpaper): HomeWallpaper {
    val path = wallpaper.path ?: return wallpaper
    if (wallpaper.kind != WallpaperKind.Photo) return wallpaper
    val theme = runCatching {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(path, bounds)
        if (bounds.outWidth <= 0) return@runCatching null
        var sample = 1
        while (bounds.outWidth / sample > 64 || bounds.outHeight / sample > 64) sample *= 2
        val bitmap = BitmapFactory.decodeFile(path, BitmapFactory.Options().apply {
            inSampleSize = sample
        }) ?: return@runCatching null
        val derived = paletteFromBitmap(bitmap, wallpaper.name)
        bitmap.recycle()
        derived
    }.getOrNull() ?: return wallpaper
    return wallpaper.copy(theme = theme)
}

internal fun saveWallpapers(context: Context, wallpapers: List<HomeWallpaper>) {
    val safe = wallpapers.ifEmpty { defaultWallpapers() }
    val array = JSONArray()
    safe.forEach { array.put(JSONObject(it.toJson())) }
    prefs(context).edit().putString(KEY_WALLPAPERS, array.toString()).apply()
}

/** Ids shown in the long-press carousel; always padded to the slot count. */
internal fun loadWallpaperSlots(context: Context, wallpapers: List<HomeWallpaper>): List<String> {
    val known = wallpapers.map { it.id }
    val saved = prefs(context).getString(KEY_WALLPAPER_SLOTS, null)
        ?.split(',')
        ?.filter { it.isNotBlank() && it in known }
        .orEmpty()
        .distinct()
    val slots = saved.take(WallpaperSlotCount).toMutableList()
    wallpapers.forEach { wallpaper ->
        if (slots.size < WallpaperSlotCount && wallpaper.id !in slots) slots += wallpaper.id
    }
    return slots
}

internal fun saveWallpaperSlots(context: Context, slots: List<String>) {
    prefs(context).edit().putString(KEY_WALLPAPER_SLOTS, slots.joinToString(",")).apply()
}

internal fun loadSelectedWallpaper(context: Context, wallpapers: List<HomeWallpaper>): HomeWallpaper {
    val id = prefs(context).getString(KEY_SELECTED_WALLPAPER, null)
    return wallpapers.firstOrNull { it.id == id } ?: wallpapers.first()
}

internal fun saveSelectedWallpaper(context: Context, id: String) {
    prefs(context).edit().putString(KEY_SELECTED_WALLPAPER, id).apply()
}

/** Copies a picked image into app storage and derives a Material You palette from it. */
internal suspend fun importPhotoWallpaper(context: Context, uri: Uri): HomeWallpaper? =
    withContext(Dispatchers.IO) {
        runCatching {
            val id = "photo-${UUID.randomUUID()}"
            val directory = File(context.filesDir, "wallpapers").apply { mkdirs() }
            val target = File(directory, "$id.jpg")
            val bitmap = context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream)
            } ?: return@runCatching null
            target.outputStream().use { output ->
                bitmap.compress(Bitmap.CompressFormat.JPEG, 92, output)
            }
            val theme = paletteFromBitmap(bitmap, "Custom wallpaper")
            bitmap.recycle()
            HomeWallpaper(
                id = id,
                name = "My wallpaper",
                kind = WallpaperKind.Photo,
                theme = theme,
                path = target.absolutePath,
            )
        }.getOrNull()
    }

internal fun deleteWallpaperFile(wallpaper: HomeWallpaper) {
    val path = wallpaper.path ?: return
    runCatching { File(path).delete() }
}

/** Pulls a calm, readable Material You palette out of an image. */
internal fun paletteFromBitmap(source: Bitmap, name: String): WallpaperTheme {
    val small = Bitmap.createScaledBitmap(source, 16, 16, true)
    var red = 0L
    var green = 0L
    var blue = 0L
    var count = 0
    for (y in 0 until small.height) {
        for (x in 0 until small.width) {
            val pixel = small.getPixel(x, y)
            red += (pixel shr 16) and 0xFF
            green += (pixel shr 8) and 0xFF
            blue += pixel and 0xFF
            count++
        }
    }
    if (small !== source) small.recycle()
    if (count == 0) return DefaultWallpaper.theme

    val average = AndroidColor.rgb(
        (red / count).toInt(),
        (green / count).toInt(),
        (blue / count).toInt(),
    )
    val hsv = FloatArray(3)
    AndroidColor.colorToHSV(average, hsv)
    // A greyish wallpaper stays monochrome: no hue may leak into the theme.
    val monochrome = hsv[1] < 0.15f
    fun tone(saturation: Float, value: Float): Color {
        val color = AndroidColor.HSVToColor(
            floatArrayOf(
                if (monochrome) 0f else hsv[0],
                if (monochrome) 0f else saturation.coerceIn(0f, 1f),
                value.coerceIn(0f, 1f),
            ),
        )
        return Color(color)
    }

    return WallpaperTheme(
        name = name,
        base = listOf(
            tone(0.55f, 0.12f),
            tone(0.5f, 0.3f),
            tone(0.45f, 0.5f),
        ),
        glows = emptyList(),
        containerColor = tone(0.22f, 0.94f),
        rowColor = tone(0.1f, 0.99f),
        inkColor = tone(0.45f, 0.16f),
        accentColor = tone(0.7f, 0.44f),
    )
}

private val wallpaperBitmaps = object : android.util.LruCache<String, Bitmap>(4) {
    override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount / 1024
}

internal fun loadWallpaperBitmap(wallpaper: HomeWallpaper, maxPx: Int): Bitmap? {
    val path = wallpaper.path ?: return null
    val key = "$path@$maxPx"
    wallpaperBitmaps.get(key)?.let { return it }
    return runCatching {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(path, bounds)
        var sample = 1
        while (bounds.outWidth / sample > maxPx || bounds.outHeight / sample > maxPx) {
            sample *= 2
        }
        val options = BitmapFactory.Options().apply { inSampleSize = sample }
        BitmapFactory.decodeFile(path, options)?.also { wallpaperBitmaps.put(key, it) }
    }.getOrNull()
}

@Composable
internal fun rememberWallpaperBitmap(wallpaper: HomeWallpaper, maxPx: Int): ImageBitmap? {
    val state by produceState<ImageBitmap?>(null, wallpaper.id, wallpaper.path) {
        value = withContext(Dispatchers.IO) {
            loadWallpaperBitmap(wallpaper, maxPx)?.asImageBitmap()
        }
    }
    return state
}

/** The home backdrop: a photo when the wallpaper has one, otherwise its gradient. */
@Composable
internal fun WallpaperCanvas(wallpaper: HomeWallpaper, modifier: Modifier = Modifier) {
    val bitmap = rememberWallpaperBitmap(wallpaper, 1440)
    Box(modifier = modifier) {
        if (bitmap != null) {
            Image(
                bitmap = bitmap,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            GradientWallpaper(wallpaper.theme, Modifier.fillMaxSize())
        }
    }
}

@Composable
internal fun GradientWallpaper(theme: WallpaperTheme, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier.drawBehind {
            drawRect(
                brush = Brush.linearGradient(
                    colors = theme.base,
                    start = Offset.Zero,
                    end = Offset(size.width, size.height),
                ),
            )
            val minDimension = minOf(size.width, size.height)
            theme.glows.forEach { glow ->
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(glow.color.copy(alpha = glow.alpha), Color.Transparent),
                        center = Offset(size.width * glow.x, size.height * glow.y),
                        radius = minDimension * glow.radius,
                    ),
                )
            }
        },
    )
}

/** Square-ish preview used by both the context-menu carousel and the manager. */
@Composable
internal fun WallpaperPreview(wallpaper: HomeWallpaper, modifier: Modifier = Modifier) {
    val bitmap = rememberWallpaperBitmap(wallpaper, 256)
    Box(modifier = modifier) {
        if (bitmap != null) {
            Image(
                bitmap = bitmap,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            GradientWallpaper(wallpaper.theme, Modifier.fillMaxSize())
        }
    }
}
