package frqme.isa.m3l

import android.content.Context
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight

/** github.com/frqme21/monochrome-font, CC BY-ND 4.0. */
private val MonochromeAviation = FontFamily(
    Font(R.font.monochrome_aviation, FontWeight.Normal),
    Font(R.font.monochrome_aviation_medium, FontWeight.Medium),
)

/** Style options surfaced in Home settings > Style. */
internal enum class HomeIconShape(val key: String, val label: String) {
    Circle("circle", "Circle"),
    Squircle("squircle", "Squircle"),
    Rounded("rounded", "Round"),
    Square("square", "Square"),
    ;

    val shape: Shape
        get() = when (this) {
            Circle -> CircleShape
            Squircle -> RoundedCornerShape(percent = 34)
            Rounded -> RoundedCornerShape(percent = 24)
            Square -> RoundedCornerShape(percent = 10)
        }

    companion object {
        fun fromKey(key: String?): HomeIconShape =
            entries.firstOrNull { it.key == key } ?: Circle
    }
}

internal enum class HomeAccent(
    val key: String,
    val label: String,
    val color: Color?,
) {
    Wallpaper("wallpaper", "Wallpaper", null),
    Matugen("matugen", "Matugen", null),
    Lavender("lavender", "Lavender", Color(0xFF6750A4)),
    Blue("blue", "Blue", Color(0xFF2563EB)),
    Teal("teal", "Teal", Color(0xFF0D9488)),
    Green("green", "Green", Color(0xFF16A34A)),
    Amber("amber", "Amber", Color(0xFFB45309)),
    Rose("rose", "Rose", Color(0xFFBE185D)),
    ;

    companion object {
        fun fromKey(key: String?): HomeAccent =
            entries.firstOrNull { it.key == key } ?: Wallpaper
    }
}

internal enum class HomeFont(val key: String, val label: String) {
    Jakarta("jakarta", "M3L"),
    Sans("sans", "Sans"),
    Serif("serif", "Serif"),
    Mono("mono", "Mono"),
    Monochrome("monochrome", "Monochrome"),
    ;

    /** null means the launcher's own stacked clock face and default label font. */
    val family: FontFamily?
        get() = when (this) {
            Jakarta -> null
            Sans -> FontFamily.SansSerif
            Serif -> FontFamily.Serif
            Mono -> FontFamily.Monospace
            Monochrome -> MonochromeAviation
        }

    companion object {
        fun fromKey(key: String?): HomeFont =
            entries.firstOrNull { it.key == key } ?: Jakarta
    }
}

internal val LocalIconShape = compositionLocalOf<Shape> { CircleShape }
internal val LocalHomeFont = compositionLocalOf<FontFamily?> { null }

private const val STYLE_PREFS = "m3l_settings"
private const val KEY_ICON_SHAPE = "style_icon_shape"
private const val KEY_ACCENT = "style_accent"
private const val KEY_FONT = "style_font"

internal fun loadIconShape(context: Context): HomeIconShape =
    HomeIconShape.fromKey(prefs(context).getString(KEY_ICON_SHAPE, null))

internal fun saveIconShape(context: Context, shape: HomeIconShape) {
    prefs(context).edit().putString(KEY_ICON_SHAPE, shape.key).apply()
}

internal fun loadHomeAccent(context: Context): HomeAccent =
    HomeAccent.fromKey(prefs(context).getString(KEY_ACCENT, null))

internal fun saveHomeAccent(context: Context, accent: HomeAccent) {
    prefs(context).edit().putString(KEY_ACCENT, accent.key).apply()
}

internal fun loadHomeFont(context: Context): HomeFont =
    HomeFont.fromKey(prefs(context).getString(KEY_FONT, null))

internal fun saveHomeFont(context: Context, font: HomeFont) {
    prefs(context).edit().putString(KEY_FONT, font.key).apply()
}

private fun prefs(context: Context) =
    context.getSharedPreferences(STYLE_PREFS, Context.MODE_PRIVATE)

/** The wallpaper palette, optionally recolored by the chosen accent. */
internal fun WallpaperTheme.withAccent(accent: HomeAccent): WallpaperTheme = when (accent) {
    HomeAccent.Wallpaper -> this
    HomeAccent.Matugen -> copy(accentColor = matugenPrimary())
    else -> accent.color?.let { copy(accentColor = it) } ?: this
}

/**
 * Material You style seed: the most chromatic colour of the wallpaper, toned
 * down to an accent that stays readable on the light surfaces.
 */
internal fun WallpaperTheme.matugenPrimary(): Color {
    fun Color.chroma(): Float {
        val hsv = FloatArray(3)
        android.graphics.Color.colorToHSV(toArgb(), hsv)
        return hsv[1]
    }
    val seed = glows.maxByOrNull { it.color.chroma() }?.color
        ?: base.maxByOrNull { it.chroma() }
        ?: accentColor
    val hsv = FloatArray(3)
    android.graphics.Color.colorToHSV(seed.toArgb(), hsv)
    val primary = android.graphics.Color.HSVToColor(
        floatArrayOf(hsv[0], hsv[1].coerceIn(0.45f, 0.8f), 0.46f),
    )
    return Color(primary)
}
