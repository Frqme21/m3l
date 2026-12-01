package frqme.isa.m3l

import android.content.Context
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.luminance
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

/** Light/dark appearance for the launcher's own surfaces. */
internal enum class HomeThemeMode(val key: String, val label: String) {
    System("system", "System"),
    Light("light", "Light"),
    Dark("dark", "Dark"),
    ;

    fun isDark(systemDark: Boolean): Boolean = when (this) {
        System -> systemDark
        Light -> false
        Dark -> true
    }

    companion object {
        fun fromKey(key: String?): HomeThemeMode =
            entries.firstOrNull { it.key == key } ?: System
    }
}

internal val LocalIconShape = compositionLocalOf<Shape> { CircleShape }
internal val LocalHomeFont = compositionLocalOf<FontFamily?> { null }

private const val STYLE_PREFS = "m3l_settings"
private const val KEY_ICON_SHAPE = "style_icon_shape"
private const val KEY_ACCENT = "style_accent"
private const val KEY_FONT = "style_font"
private const val KEY_THEME_MODE = "style_theme_mode"
private const val KEY_DOCK_BACKGROUND = "style_dock_background"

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

internal fun loadThemeMode(context: Context): HomeThemeMode =
    HomeThemeMode.fromKey(prefs(context).getString(KEY_THEME_MODE, null))

internal fun saveThemeMode(context: Context, mode: HomeThemeMode) {
    prefs(context).edit().putString(KEY_THEME_MODE, mode.key).apply()
}

/** Whether the dock draws its glass container behind the icons. */
internal fun loadDockBackground(context: Context): Boolean =
    prefs(context).getBoolean(KEY_DOCK_BACKGROUND, true)

internal fun saveDockBackground(context: Context, enabled: Boolean) {
    prefs(context).edit().putBoolean(KEY_DOCK_BACKGROUND, enabled).apply()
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

/**
 * Re-tones the light wallpaper palette into a dark one. The hue comes from the
 * wallpaper itself, so a dark theme still belongs to the selected wallpaper,
 * while the wallpaper photo or gradient stays exactly as it is.
 */
internal fun WallpaperTheme.withAppearance(dark: Boolean): WallpaperTheme {
    if (!dark) return this
    val hueSource = base.firstOrNull() ?: accentColor
    return copy(
        containerColor = hueSource.tintedSurface(saturation = 0.30f, value = 0.10f),
        rowColor = hueSource.tintedSurface(saturation = 0.24f, value = 0.18f),
        inkColor = hueSource.tintedSurface(saturation = 0.05f, value = 0.95f),
        accentColor = accentColor.liftedForDark(),
    )
}

/**
 * Neutral surface for the search bars: the launcher's dark surface in dark
 * mode, plain white in light mode, instead of a wallpaper-tinted tone.
 */
internal fun WallpaperTheme.searchBarSurface(): Color =
    if (inkColor.luminance() > 0.5f) containerColor else Color.White

private fun Color.tintedSurface(saturation: Float, value: Float): Color {
    val hsv = FloatArray(3)
    android.graphics.Color.colorToHSV(toArgb(), hsv)
    // Greyscale wallpapers stay grey instead of picking up a stray hue.
    val hue = if (hsv[1] < 0.06f) 0f else hsv[0]
    val color = android.graphics.Color.HSVToColor(
        floatArrayOf(hue, saturation.coerceIn(0f, 1f), value.coerceIn(0f, 1f)),
    )
    return Color(color)
}

/** Keeps accents readable on the dark surfaces. */
private fun Color.liftedForDark(): Color {
    val hsv = FloatArray(3)
    android.graphics.Color.colorToHSV(toArgb(), hsv)
    val color = android.graphics.Color.HSVToColor(
        floatArrayOf(
            hsv[0],
            hsv[1].coerceIn(0.30f, 0.85f),
            if (hsv[2] < 0.72f) 0.78f else hsv[2],
        ),
    )
    return Color(color)
}
