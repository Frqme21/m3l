package frqme.isa.m3l

import android.content.Context
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Alarm
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.OpenInFull
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlinx.coroutines.launch

// ---------------------------------------------------------------------------
// Widget registry and persistence
// ---------------------------------------------------------------------------

internal enum class HomeWidgetId(
    val key: String,
    val label: String,
    val description: String,
) {
    Glance("glance", "At a Glance", "Date, weather and your next event"),
    Weather("weather", "Weather card", "Pastel card with condition and highs"),
    Battery("battery", "Battery badge", "Scalloped badge with a live ring"),
    Visualizer("visualizer", "Audio visualizer", "Frequency bars for what is playing"),
    Search("search", "Search pill", "Google search bar for apps and the web"),
}

private const val KEY_ENABLED_WIDGETS = "widgets_enabled"
private const val KEY_SEARCH_WIDGET_MIGRATED = "widgets_search_migrated"
private val DefaultHomeWidgets = setOf(
    HomeWidgetId.Glance,
    HomeWidgetId.Weather,
    HomeWidgetId.Battery,
    HomeWidgetId.Search,
)

internal fun loadHomeWidgets(context: Context): Set<HomeWidgetId> {
    val prefs = context.getSharedPreferences(PREFS_WIDGETS, Context.MODE_PRIVATE)
    val raw = prefs.getString(KEY_ENABLED_WIDGETS, null) ?: return DefaultHomeWidgets
    val saved = raw.split(',')
        .mapNotNull { key -> HomeWidgetId.entries.firstOrNull { it.key == key } }
        .toSet()
    // The search pill became a widget after installs already had a saved widget set,
    // so keep it on for the first launch after the update.
    if (!prefs.getBoolean(KEY_SEARCH_WIDGET_MIGRATED, false)) {
        prefs.edit().putBoolean(KEY_SEARCH_WIDGET_MIGRATED, true).apply()
        return saved + HomeWidgetId.Search
    }
    return saved
}

internal fun saveHomeWidgets(context: Context, widgets: Set<HomeWidgetId>) {
    context.getSharedPreferences(PREFS_WIDGETS, Context.MODE_PRIVATE)
        .edit()
        .putString(KEY_ENABLED_WIDGETS, widgets.joinToString(",") { it.key })
        .putBoolean(KEY_SEARCH_WIDGET_MIGRATED, true)
        .apply()
}

// ---------------------------------------------------------------------------
// Widget placement
// ---------------------------------------------------------------------------

private const val KEY_WIDGET_LAYOUT = "widget_layout"
private const val KEY_WIDGET_BACKDROP = "widget_backdrop"

private const val KEY_WIDGET_SCALE = "widget_scale"

/** How a card paints its own background, chosen by long-pressing it. */
internal enum class WidgetBackdrop(val key: String, val label: String) {
    None("none", "None"),
    Clear("clear", "Clear"),
    Soft("soft", "Soft"),
    Filled("filled", "Filled"),
    ;

    val fillAlpha: Float
        get() = when (this) {
            None -> 0f
            Clear -> 0.1f
            Soft -> 0.34f
            Filled -> 0.66f
        }

    val showsBorder: Boolean
        get() = this == Clear

    companion object {
        fun fromKey(key: String?): WidgetBackdrop =
            entries.firstOrNull { it.key == key } ?: Filled
    }
}

internal fun loadWidgetBackdrop(context: Context, key: String): WidgetBackdrop {
    val raw = context.getSharedPreferences(PREFS_WIDGETS, Context.MODE_PRIVATE)
        .getString(KEY_WIDGET_BACKDROP, null) ?: return WidgetBackdrop.Filled
    val entry = raw.split(';').firstOrNull { it.startsWith("$key:") }
        ?: return WidgetBackdrop.Filled
    return WidgetBackdrop.fromKey(entry.substringAfter(':'))
}

internal fun saveWidgetBackdrop(context: Context, key: String, backdrop: WidgetBackdrop) {
    val prefs = context.getSharedPreferences(PREFS_WIDGETS, Context.MODE_PRIVATE)
    val kept = prefs.getString(KEY_WIDGET_BACKDROP, null).orEmpty()
        .split(';')
        .filter { it.isNotBlank() && !it.startsWith("$key:") }
    val updated = (kept + "$key:${backdrop.key}").joinToString(";")
    prefs.edit().putString(KEY_WIDGET_BACKDROP, updated).apply()
}

/** Width and height multipliers, each snapped to the resize grid. */
internal data class WidgetScale(val x: Float = 1f, val y: Float = 1f)

/** Per-item size multipliers. Older saves stored one value; it becomes both axes. */
internal fun loadWidgetScale(context: Context, key: String): WidgetScale {
    val raw = context.getSharedPreferences(PREFS_WIDGETS, Context.MODE_PRIVATE)
        .getString(KEY_WIDGET_SCALE, null) ?: return WidgetScale()
    val entry = raw.split(';').firstOrNull { it.startsWith("$key:") }
        ?: return WidgetScale()
    val parts = entry.substringAfter(':').split(',')
    val first = parts.getOrNull(0)?.toFloatOrNull()
    val x = first
    val y = parts.getOrNull(1)?.toFloatOrNull() ?: first
    return WidgetScale(
        x = snapWidgetScale(x ?: 1f),
        y = snapWidgetScale(y ?: 1f),
    )
}

internal fun saveWidgetScale(context: Context, key: String, scale: WidgetScale) {
    val prefs = context.getSharedPreferences(PREFS_WIDGETS, Context.MODE_PRIVATE)
    val kept = prefs.getString(KEY_WIDGET_SCALE, null).orEmpty()
        .split(';')
        .filter { it.isNotBlank() && !it.startsWith("$key:") }
    val updated = (kept + "$key:${scale.x},${scale.y}").joinToString(";")
    prefs.edit().putString(KEY_WIDGET_SCALE, updated).apply()
}

/** Where a widget sits inside the draggable area, as 0f..1f on each axis. */
internal fun loadWidgetFraction(
    context: Context,
    widget: String,
    fallback: Offset,
): Offset {
    val raw = context.getSharedPreferences(PREFS_WIDGETS, Context.MODE_PRIVATE)
        .getString(KEY_WIDGET_LAYOUT, null) ?: return fallback
    val entry = raw.split(';').firstOrNull { it.startsWith("$widget:") }
        ?: return fallback
    val parts = entry.substringAfter(':').split(',')
    val x = parts.getOrNull(0)?.toFloatOrNull() ?: return fallback
    val y = parts.getOrNull(1)?.toFloatOrNull() ?: return fallback
    return Offset(x.coerceIn(0f, 1f), y.coerceIn(0f, 1f))
}

internal fun saveWidgetFraction(context: Context, widget: String, fraction: Offset) {
    val prefs = context.getSharedPreferences(PREFS_WIDGETS, Context.MODE_PRIVATE)
    val kept = prefs.getString(KEY_WIDGET_LAYOUT, null).orEmpty()
        .split(';')
        .filter { it.isNotBlank() && !it.startsWith("$widget:") }
    val updated = (kept + "$widget:${fraction.x},${fraction.y}").joinToString(";")
    prefs.edit().putString(KEY_WIDGET_LAYOUT, updated).apply()
}

// ---------------------------------------------------------------------------
// Shared two-tone palette
// ---------------------------------------------------------------------------

internal fun WallpaperTheme.widgetLightTone(): Color =
    lerp(accentColor, rowColor, 0.3f)

internal fun WallpaperTheme.widgetDeepTone(): Color =
    lerp(glows.getOrNull(1)?.color ?: accentColor, rowColor, 0.12f)

// ---------------------------------------------------------------------------
// At a Glance
// ---------------------------------------------------------------------------

@Composable
internal fun AtAGlanceWidget(
    theme: WallpaperTheme,
    weather: WeatherNow?,
    agenda: AgendaEntry?,
    nowPlaying: NowPlaying? = null,
    onMediaToggle: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val clock = rememberClockDisplay()
    val light = theme.widgetLightTone()
    val deep = theme.widgetDeepTone()
    val ink = theme.onWallpaperInk

    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = "${clock.weekday} ${clock.day}",
            style = MaterialTheme.typography.labelLarge.copy(
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.2.sp,
            ),
            color = ink.copy(alpha = 0.8f),
        )

        if (weather != null) {
            Dot(ink)
            WeatherGlyph(
                kind = weather.kind,
                accent = deep,
                secondary = light,
                modifier = Modifier.size(15.dp),
            )
            Spacer(Modifier.width(4.dp))
            Text(
                text = "${weather.tempC}°",
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = ink,
            )
        }

        if (nowPlaying != null) {
            Dot(ink)
            Row(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .clip(RoundedCornerShape(50))
                    .clickable(onClick = onMediaToggle)
                    .padding(horizontal = 2.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = if (nowPlaying.isPlaying) {
                        Icons.Outlined.Pause
                    } else {
                        Icons.Outlined.PlayArrow
                    },
                    contentDescription = if (nowPlaying.isPlaying) {
                        "Pause"
                    } else {
                        "Play"
                    },
                    tint = ink.copy(alpha = 0.85f),
                    modifier = Modifier.size(15.dp),
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    text = nowPlaying.artist?.let { "${nowPlaying.title} · $it" }
                        ?: nowPlaying.title,
                    style = MaterialTheme.typography.labelLarge,
                    color = ink.copy(alpha = 0.82f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        } else if (agenda != null) {
            Dot(ink)
            if (agenda.isAlarm) {
                Icon(
                    imageVector = Icons.Outlined.Alarm,
                    contentDescription = null,
                    tint = ink.copy(alpha = 0.8f),
                    modifier = Modifier.size(14.dp),
                )
                Spacer(Modifier.width(4.dp))
            }
            Text(
                text = "${agenda.title} · ${agenda.time}",
                modifier = Modifier.weight(1f, fill = false),
                style = MaterialTheme.typography.labelLarge,
                color = ink.copy(alpha = 0.72f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun Dot(ink: Color) {
    Box(
        modifier = Modifier
            .padding(horizontal = 8.dp)
            .size(3.dp)
            .clip(RoundedCornerShape(50))
            .background(ink.copy(alpha = 0.35f)),
    )
}

// ---------------------------------------------------------------------------
// Weather card
// ---------------------------------------------------------------------------

@Composable
internal fun WeatherPillCard(
    theme: WallpaperTheme,
    weather: WeatherNow?,
    modifier: Modifier = Modifier,
    backdrop: WidgetBackdrop = WidgetBackdrop.Filled,
) {
    val light = theme.widgetLightTone()
    val deep = theme.widgetDeepTone()
    val ink = theme.inkColor

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(30.dp),
        color = light.copy(alpha = backdrop.fillAlpha),
        contentColor = ink,
        border = if (backdrop.showsBorder) {
            BorderStroke(1.dp, ink.copy(alpha = 0.16f))
        } else {
            null
        },
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 18.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (weather != null) "${weather.tempC}°" else "--°",
                    style = MaterialTheme.typography.headlineLarge.copy(
                        fontFamily = StackedClockFont,
                        fontWeight = FontWeight.Black,
                        fontSize = 34.sp,
                        lineHeight = 36.sp,
                    ),
                    color = deep,
                )
                Text(
                    text = weather?.label ?: "Set up location",
                    style = MaterialTheme.typography.labelMedium,
                    color = ink.copy(alpha = 0.7f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (weather != null) {
                    Text(
                        text = "H ${weather.highC}°  L ${weather.lowC}°",
                        style = MaterialTheme.typography.labelSmall,
                        color = ink.copy(alpha = 0.5f),
                    )
                }
            }
            WeatherGlyph(
                kind = weather?.kind ?: WeatherKind.Sun,
                accent = deep,
                secondary = theme.accentColor,
                modifier = Modifier.size(46.dp),
            )
        }
    }
}

@Composable
private fun WeatherGlyph(
    kind: WeatherKind,
    accent: Color,
    secondary: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier) {
        val unit = size.minDimension
        val cloudCenter = Offset(size.width * 0.46f, size.height * 0.6f)
        val sunCenter = Offset(size.width * 0.66f, size.height * 0.32f)

        fun drawSun(center: Offset, radius: Float) {
            drawCircle(accent, radius = radius, center = center)
            val rayLength = radius * 0.5f
            repeat(8) { step ->
                val angle = step / 8f * 2f * PI.toFloat()
                val inner = radius * 1.32f
                drawLine(
                    color = accent,
                    start = Offset(
                        center.x + cos(angle) * inner,
                        center.y + sin(angle) * inner,
                    ),
                    end = Offset(
                        center.x + cos(angle) * (inner + rayLength),
                        center.y + sin(angle) * (inner + rayLength),
                    ),
                    strokeWidth = unit * 0.07f,
                    cap = StrokeCap.Round,
                )
            }
        }

        fun drawCloud(color: Color, center: Offset, scale: Float) {
            val r = unit * 0.2f * scale
            drawCircle(color, r, Offset(center.x - r * 0.9f, center.y))
            drawCircle(color, r * 1.15f, Offset(center.x, center.y - r * 0.45f))
            drawCircle(color, r * 0.85f, Offset(center.x + r * 1.05f, center.y + r * 0.1f))
            drawRoundRect(
                color = color,
                topLeft = Offset(center.x - r * 1.5f, center.y),
                size = Size(r * 3f, r * 0.95f),
                cornerRadius = CornerRadius(r * 0.48f),
            )
        }

        when (kind) {
            WeatherKind.Sun -> drawSun(center.copy(x = size.width / 2f, y = size.height / 2f), unit * 0.18f)
            WeatherKind.PartlyCloudy -> {
                drawSun(sunCenter, unit * 0.14f)
                drawCloud(accent, cloudCenter, 0.9f)
            }
            WeatherKind.Cloudy -> drawCloud(accent, cloudCenter, 1f)
            WeatherKind.Rain -> {
                drawCloud(accent, cloudCenter, 0.95f)
                repeat(3) { index ->
                    val x = size.width * (0.3f + index * 0.2f)
                    drawLine(
                        color = secondary,
                        start = Offset(x, size.height * 0.8f),
                        end = Offset(x - unit * 0.04f, size.height * 0.95f),
                        strokeWidth = unit * 0.07f,
                        cap = StrokeCap.Round,
                    )
                }
            }
            WeatherKind.Snow -> {
                drawCloud(accent, cloudCenter, 0.95f)
                repeat(3) { index ->
                    drawCircle(
                        color = secondary,
                        radius = unit * 0.035f,
                        center = Offset(size.width * (0.32f + index * 0.18f), size.height * 0.87f),
                    )
                }
            }
            WeatherKind.Storm -> {
                drawCloud(accent, cloudCenter, 0.95f)
                val bolt = Path().apply {
                    moveTo(size.width * 0.52f, size.height * 0.7f)
                    lineTo(size.width * 0.42f, size.height * 0.86f)
                    lineTo(size.width * 0.52f, size.height * 0.86f)
                    lineTo(size.width * 0.46f, size.height * 1f)
                    lineTo(size.width * 0.62f, size.height * 0.8f)
                    lineTo(size.width * 0.51f, size.height * 0.8f)
                    close()
                }
                drawPath(bolt, accent)
            }
            WeatherKind.Fog -> {
                repeat(3) { index ->
                    val y = size.height * (0.4f + index * 0.2f)
                    drawLine(
                        color = accent,
                        start = Offset(size.width * 0.2f, y),
                        end = Offset(size.width * 0.82f, y),
                        strokeWidth = unit * 0.08f,
                        cap = StrokeCap.Round,
                    )
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Battery badge
// ---------------------------------------------------------------------------

@Composable
internal fun BatteryCloverCard(
    theme: WallpaperTheme,
    battery: BatteryInfo,
    modifier: Modifier = Modifier,
    backdrop: WidgetBackdrop = WidgetBackdrop.Filled,
) {
    val light = theme.widgetLightTone()
    val deep = theme.widgetDeepTone()
    val ink = theme.inkColor

    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val radius = size.minDimension * 0.41f
            drawPath(
                path = scallopedCirclePath(center, radius, lobes = 4, depth = 0.13f),
                color = light.copy(alpha = backdrop.fillAlpha),
            )
            if (backdrop.showsBorder) {
                drawPath(
                    path = scallopedCirclePath(center, radius, lobes = 4, depth = 0.13f),
                    color = ink.copy(alpha = 0.16f),
                    style = Stroke(width = size.minDimension * 0.012f),
                )
            }

            val ringRadius = radius * 0.62f
            val stroke = size.minDimension * 0.075f
            drawCircle(
                color = deep.copy(alpha = 0.16f),
                radius = ringRadius,
                center = center,
                style = Stroke(width = stroke),
            )
            drawArc(
                color = deep,
                startAngle = -90f,
                sweepAngle = 360f * (battery.percent / 100f),
                useCenter = false,
                topLeft = Offset(center.x - ringRadius, center.y - ringRadius),
                size = Size(ringRadius * 2f, ringRadius * 2f),
                style = Stroke(width = stroke, cap = StrokeCap.Round),
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "${battery.percent}%",
                style = MaterialTheme.typography.titleMedium.copy(
                    fontFamily = StackedClockFont,
                    fontWeight = FontWeight.Black,
                    fontSize = 19.sp,
                    lineHeight = 20.sp,
                ),
                color = ink,
            )
            if (battery.charging) {
                Text(
                    text = "CHARGING",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.8.sp,
                        fontSize = 7.sp,
                        lineHeight = 8.sp,
                    ),
                    color = deep,
                )
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Audio visualizer
// ---------------------------------------------------------------------------

@Composable
internal fun AudioVisualizerCard(
    theme: WallpaperTheme,
    state: AudioBandsState,
    modifier: Modifier = Modifier,
    backdrop: WidgetBackdrop = WidgetBackdrop.Filled,
) {
    val light = theme.widgetLightTone()
    val deep = theme.widgetDeepTone()
    val accent = theme.accentColor
    val ink = theme.inkColor
    val enabled = state.status == AudioStatus.Running

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(30.dp),
        color = light.copy(alpha = backdrop.fillAlpha * 0.85f),
        contentColor = ink,
        border = if (backdrop.showsBorder) {
            BorderStroke(1.dp, ink.copy(alpha = 0.16f))
        } else {
            null
        },
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(
                    if (enabled) Modifier else {
                        Modifier.clickable { state.requestPermission() }
                    },
                ),
            contentAlignment = Alignment.Center,
        ) {
            if (enabled) {
                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                ) {
                    val count = AUDIO_BAND_COUNT
                    val gap = size.width * 0.024f
                    val barWidth = ((size.width - gap * (count - 1)) / count).coerceAtLeast(1f)
                    val levels = state.levels
                    for (index in 0 until count) {
                        val level = levels.getOrElse(index) { 0f }
                        val barHeight = size.height * (0.16f + 0.84f * level)
                        val x = index * (barWidth + gap)
                        drawRoundRect(
                            color = if (index % 2 == 0) deep else accent,
                            topLeft = Offset(x, (size.height - barHeight) / 2f),
                            size = Size(barWidth, barHeight),
                            cornerRadius = CornerRadius(barWidth / 2f),
                        )
                    }
                }
            } else {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = when (state.status) {
                            AudioStatus.NeedsPermission -> "Tap to enable audio"
                            AudioStatus.Unavailable -> "Waiting for audio"
                            else -> "Visualizer"
                        },
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = deep,
                    )
                    Text(
                        text = if (state.status == AudioStatus.Unavailable) {
                            "Play something to bring the bars to life"
                        } else {
                            "Live frequency bars"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = ink.copy(alpha = 0.55f),
                    )
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// ---------------------------------------------------------------------------
// Free-floating home canvas
// ---------------------------------------------------------------------------

/** Every item that can be moved and resized on the home screen. */
private enum class CanvasItem(
    val key: String,
    val title: String,
    val removable: Boolean,
    val hasBackdrop: Boolean,
) {
    Clock("clock", "Clock", removable = false, hasBackdrop = false),
    Glance("glance", "At a Glance", removable = true, hasBackdrop = true),
    Weather("weather", "Weather card", removable = true, hasBackdrop = true),
    Battery("battery", "Battery badge", removable = true, hasBackdrop = true),
    Visualizer("visualizer", "Audio visualizer", removable = true, hasBackdrop = true),
    Search("search", "Search pill", removable = true, hasBackdrop = false),
    ;

    fun asWidget(): HomeWidgetId? = when (this) {
        Glance -> HomeWidgetId.Glance
        Weather -> HomeWidgetId.Weather
        Battery -> HomeWidgetId.Battery
        Visualizer -> HomeWidgetId.Visualizer
        Search -> HomeWidgetId.Search
        Clock -> null
    }
}

private val CanvasBaseSizes = mapOf(
    CanvasItem.Clock to DpSize(232.dp, 158.dp),
    CanvasItem.Glance to DpSize(300.dp, 42.dp),
    CanvasItem.Weather to DpSize(176.dp, 96.dp),
    CanvasItem.Battery to DpSize(96.dp, 96.dp),
    CanvasItem.Visualizer to DpSize(178.dp, 96.dp),
    CanvasItem.Search to DpSize(300.dp, 56.dp),
)

private val CanvasDefaultFractions = mapOf(
    CanvasItem.Clock to Offset(0.5f, 0.02f),
    CanvasItem.Glance to Offset(0.5f, 0.24f),
    CanvasItem.Weather to Offset(0.02f, 0.66f),
    CanvasItem.Battery to Offset(0.88f, 0.74f),
    CanvasItem.Visualizer to Offset(0.28f, 0.46f),
    CanvasItem.Search to Offset(0.5f, 1f),
)

private const val MinWidgetScale = 0.7f
private const val MaxWidgetScale = 1.7f
private const val WidgetScaleStep = 0.1f

/** Resizing lands on a fixed grid of sizes instead of any in-between value. */
private fun snapWidgetScale(value: Float): Float =
    (kotlin.math.round(value / WidgetScaleStep) * WidgetScaleStep)
        .coerceIn(MinWidgetScale, MaxWidgetScale)

private fun snappedWidgetScale(x: Float, y: Float): WidgetScale =
    WidgetScale(snapWidgetScale(x), snapWidgetScale(y))

/** Nearest position to [desired] that does not touch any rect in [others]. */
private fun resolveFreeSpot(
    desired: Offset,
    size: Size,
    bounds: Rect,
    others: List<Rect>,
    gap: Float,
): Offset {
    fun free(spot: Offset): Boolean = others.none { rect ->
        spot.x < rect.right + gap &&
            spot.x + size.width > rect.left - gap &&
            spot.y < rect.bottom + gap &&
            spot.y + size.height > rect.top - gap
    }

    val clamped = Offset(
        desired.x.coerceIn(bounds.left, bounds.right),
        desired.y.coerceIn(bounds.top, bounds.bottom),
    )
    if (free(clamped)) return clamped

    // Grid search outward from the drop point; the first (nearest) free slot wins.
    val step = 10f
    var best: Offset? = null
    var bestDistance = Float.MAX_VALUE
    var y = bounds.top
    while (y <= bounds.bottom) {
        var x = bounds.left
        while (x <= bounds.right) {
            val spot = Offset(x, y)
            if (free(spot)) {
                val dx = spot.x - desired.x
                val dy = spot.y - desired.y
                val distance = dx * dx + dy * dy
                if (distance < bestDistance) {
                    bestDistance = distance
                    best = spot
                }
            }
            x += step
        }
        y += step
    }
    return best ?: clamped
}

/**
 * The home-screen canvas: clock, At a Glance and the card widgets all float,
 * drag anywhere above the dock, resize from the corner handle, and drop into
 * the nearest free slot so nothing overlaps. Layout, size and tone persist.
 */
@Composable
internal fun FloatingHomeWidgets(
    theme: WallpaperTheme,
    weather: WeatherNow?,
    battery: BatteryInfo,
    audio: AudioBandsState,
    agenda: AgendaEntry?,
    nowPlaying: NowPlaying?,
    onMediaToggle: () -> Unit,
    clockStyle: HomeWidgetStyle,
    showClockDate: Boolean,
    enabled: Set<HomeWidgetId>,
    onDisableWidget: (HomeWidgetId) -> Unit,
    onSearch: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val haptics = LocalHapticFeedback.current
    var editing by remember { mutableStateOf<CanvasItem?>(null) }
    var customizing by remember { mutableStateOf<CanvasItem?>(null) }

    val items = remember(enabled) {
        buildList {
            add(CanvasItem.Clock)
            if (HomeWidgetId.Glance in enabled) add(CanvasItem.Glance)
            if (HomeWidgetId.Weather in enabled) add(CanvasItem.Weather)
            if (HomeWidgetId.Battery in enabled) add(CanvasItem.Battery)
            if (HomeWidgetId.Visualizer in enabled) add(CanvasItem.Visualizer)
            if (HomeWidgetId.Search in enabled) add(CanvasItem.Search)
        }
    }

    val fractions = remember(items) {
        mutableStateMapOf<CanvasItem, Offset>().apply {
            items.forEach { item ->
                put(
                    item,
                    loadWidgetFraction(
                        context,
                        item.key,
                        CanvasDefaultFractions.getValue(item),
                    ),
                )
            }
        }
    }
    val scales = remember(items) {
        mutableStateMapOf<CanvasItem, WidgetScale>().apply {
            items.forEach { item -> put(item, loadWidgetScale(context, item.key)) }
        }
    }
    val backdrops = remember(items) {
        mutableStateMapOf<CanvasItem, WidgetBackdrop>().apply {
            items.forEach { item -> put(item, loadWidgetBackdrop(context, item.key)) }
        }
    }

    BoxWithConstraints(modifier = modifier) {
        val canvasWidth = constraints.maxWidth.toFloat()
        val canvasHeight = constraints.maxHeight.toFloat()
        val marginPx = with(density) { 12.dp.toPx() }
        val reservedBottomPx = with(density) { 120.dp.toPx() }
        val topPx = WindowInsets.statusBars.getTop(density) + with(density) { 8.dp.toPx() }
        val bottomEdgePx = canvasHeight - WindowInsets.navigationBars.getBottom(density) -
            reservedBottomPx
        val gapPx = with(density) { 10.dp.toPx() }

        fun itemSize(item: CanvasItem): Size {
            val base = CanvasBaseSizes.getValue(item)
            val itemScale = scales[item] ?: WidgetScale()
            return Size(
                with(density) { base.width.toPx() } * itemScale.x,
                with(density) { base.height.toPx() } * itemScale.y,
            )
        }

        fun itemBounds(item: CanvasItem): Rect {
            val size = itemSize(item)
            return Rect(
                marginPx,
                topPx,
                (canvasWidth - size.width - marginPx).coerceAtLeast(marginPx),
                (bottomEdgePx - size.height).coerceAtLeast(topPx),
            )
        }

        fun itemOffset(item: CanvasItem, fraction: Offset): Offset {
            val bounds = itemBounds(item)
            return Offset(
                bounds.left + (bounds.right - bounds.left) * fraction.x,
                bounds.top + (bounds.bottom - bounds.top) * fraction.y,
            )
        }

        fun fractionAt(item: CanvasItem, spot: Offset): Offset {
            val bounds = itemBounds(item)
            return Offset(
                if (bounds.right > bounds.left) {
                    ((spot.x - bounds.left) / (bounds.right - bounds.left)).coerceIn(0f, 1f)
                } else {
                    0f
                },
                if (bounds.bottom > bounds.top) {
                    ((spot.y - bounds.top) / (bounds.bottom - bounds.top)).coerceIn(0f, 1f)
                } else {
                    0f
                },
            )
        }

        fun settle(item: CanvasItem, desired: Offset) {
            val others = items
                .filter { it != item }
                .map { other ->
                    Rect(itemOffset(other, fractions.getValue(other)), itemSize(other))
                }
            val resolved = resolveFreeSpot(
                desired = desired,
                size = itemSize(item),
                bounds = itemBounds(item),
                others = others,
                gap = gapPx,
            )
            val fraction = fractionAt(item, resolved)
            fractions[item] = fraction
            saveWidgetFraction(context, item.key, fraction)
        }

        if (editing != null) {
            // Tap anywhere off a widget to leave edit mode.
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(editing) {
                        detectTapGestures {
                            editing = null
                            customizing = null
                        }
                    },
            )
        }

        items.forEach { item ->
            val itemScale = scales[item] ?: WidgetScale()
            val base = CanvasBaseSizes.getValue(item)
            DraggableWidget(
                item = item,
                theme = theme,
                size = DpSize(base.width * itemScale.x, base.height * itemScale.y),
                scaleX = itemScale.x,
                scaleY = itemScale.y,
                bounds = itemBounds(item),
                fraction = fractions[item] ?: CanvasDefaultFractions.getValue(item),
                editing = editing == item,
                onLongPress = {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    editing = item
                    customizing = item
                },
                onExitEdit = {
                    if (editing == item) editing = null
                    if (customizing == item) customizing = null
                },
                onRemove = {
                    editing = null
                    customizing = null
                    item.asWidget()?.let(onDisableWidget)
                },
                onScale = { x, y ->
                    val snapped = snappedWidgetScale(x, y)
                    scales[item] = snapped
                    saveWidgetScale(context, item.key, snapped)
                },
                onPlace = { desired -> settle(item, desired) },
                onTap = { if (item == CanvasItem.Search) onSearch() },
                onScaleDone = {
                    settle(item, itemOffset(item, fractions.getValue(item)))
                    saveWidgetScale(context, item.key, scales[item] ?: WidgetScale())
                },
            ) {
                CanvasItemContent(
                    item = item,
                    theme = theme,
                    weather = weather,
                    battery = battery,
                    audio = audio,
                    agenda = agenda,
                    nowPlaying = nowPlaying,
                    onMediaToggle = onMediaToggle,
                    clockStyle = clockStyle,
                    showClockDate = showClockDate,
                    scaleX = itemScale.x,
                    scaleY = itemScale.y,
                    backdrop = backdrops[item] ?: WidgetBackdrop.Filled,
                )
            }
        }

        customizing?.let { item ->
            WidgetTuneSheet(
                theme = theme,
                item = item,
                backdrop = backdrops[item] ?: WidgetBackdrop.Filled,
                scale = scales[item] ?: WidgetScale(),
                onBackdrop = { option ->
                    backdrops[item] = option
                    saveWidgetBackdrop(context, item.key, option)
                },
                onScale = { x, y ->
                    val snapped = snappedWidgetScale(x, y)
                    scales[item] = snapped
                    saveWidgetScale(context, item.key, snapped)
                    settle(item, itemOffset(item, fractions.getValue(item)))
                },
                onResetPosition = {
                    val fallback = CanvasDefaultFractions.getValue(item)
                    fractions[item] = fallback
                    saveWidgetFraction(context, item.key, fallback)
                },
                onRemove = {
                    editing = null
                    customizing = null
                    item.asWidget()?.let(onDisableWidget)
                },
                onDone = {
                    editing = null
                    customizing = null
                },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 136.dp),
            )
        }
    }
}

@Composable
private fun CanvasItemContent(
    item: CanvasItem,
    theme: WallpaperTheme,
    weather: WeatherNow?,
    battery: BatteryInfo,
    audio: AudioBandsState,
    agenda: AgendaEntry?,
    nowPlaying: NowPlaying?,
    onMediaToggle: () -> Unit,
    clockStyle: HomeWidgetStyle,
    showClockDate: Boolean,
    scaleX: Float,
    scaleY: Float,
    backdrop: WidgetBackdrop,
) {
    val borderColor = theme.inkColor.copy(alpha = 0.16f)
    // Text stays inside the card, so scale it by the tighter of the two axes.
    val textScale = minOf(scaleX, scaleY)
    when (item) {
        CanvasItem.Clock -> HomeClockWidget(
            style = clockStyle,
            theme = theme,
            showDateLabel = showClockDate,
            numberScale = textScale,
            modifier = Modifier.fillMaxSize(),
        )
        CanvasItem.Glance -> Surface(
            modifier = Modifier.fillMaxSize(),
            shape = RoundedCornerShape(50),
            color = theme.widgetLightTone().copy(alpha = backdrop.fillAlpha),
            border = if (backdrop.showsBorder) BorderStroke(1.dp, borderColor) else null,
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                AtAGlanceWidget(
                    theme = theme,
                    weather = weather,
                    agenda = agenda,
                    nowPlaying = nowPlaying,
                    onMediaToggle = onMediaToggle,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
        CanvasItem.Weather -> WeatherPillCard(
            theme = theme,
            weather = weather,
            backdrop = backdrop,
            modifier = Modifier.fillMaxSize(),
        )
        CanvasItem.Battery -> BatteryCloverCard(
            theme = theme,
            battery = battery,
            backdrop = backdrop,
            modifier = Modifier.fillMaxSize(),
        )
        CanvasItem.Visualizer -> AudioVisualizerCard(
            theme = theme,
            state = audio,
            backdrop = backdrop,
            modifier = Modifier.fillMaxSize(),
        )
        // Taps and long presses are handled by the canvas so the pill stays movable.
        CanvasItem.Search -> HomeSearchPill(
            theme = theme,
            onClick = {},
            tappable = false,
            pillHeight = 56.dp * scaleY,
            modifier = Modifier.fillMaxSize(),
        )
    }
}

/** Long-press panel: backdrop tone, size presets, position reset, remove. */
@Composable
private fun WidgetTuneSheet(
    theme: WallpaperTheme,
    item: CanvasItem,
    backdrop: WidgetBackdrop,
    scale: WidgetScale,
    onBackdrop: (WidgetBackdrop) -> Unit,
    onScale: (Float, Float) -> Unit,
    onResetPosition: () -> Unit,
    onRemove: () -> Unit,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(28.dp),
        color = theme.containerColor,
        shadowElevation = 18.dp,
    ) {
        Column(modifier = Modifier.padding(horizontal = 18.dp, vertical = 16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.title,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Bold,
                        ),
                        color = theme.inkColor,
                    )
                    Text(
                        text = "Drag to move · corner handle to resize",
                        style = MaterialTheme.typography.labelSmall,
                        color = theme.inkColor.copy(alpha = 0.55f),
                    )
                }
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(theme.rowColor)
                        .clickable(onClick = onDone),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = "Done",
                        tint = theme.inkColor.copy(alpha = 0.6f),
                        modifier = Modifier.size(16.dp),
                    )
                }
            }

            if (item.hasBackdrop) {
                Spacer(Modifier.height(14.dp))
                SectionLabel("Background", theme)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    WidgetBackdrop.entries.forEach { option ->
                        TuneChip(
                            theme = theme,
                            label = option.label,
                            selected = option == backdrop,
                            onClick = { onBackdrop(option) },
                        )
                    }
                }
            }

            Spacer(Modifier.height(14.dp))
            SectionLabel("Width", theme)
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(
                    "Narrow" to 0.8f,
                    "Normal" to 1f,
                    "Wide" to 1.3f,
                ).forEach { (label, preset) ->
                    TuneChip(
                        theme = theme,
                        label = label,
                        selected = kotlin.math.abs(scale.x - preset) < 0.05f,
                        onClick = { onScale(preset, scale.y) },
                    )
                }
            }

            Spacer(Modifier.height(14.dp))
            SectionLabel("Height", theme)
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(
                    "Short" to 0.8f,
                    "Normal" to 1f,
                    "Tall" to 1.3f,
                ).forEach { (label, preset) ->
                    TuneChip(
                        theme = theme,
                        label = label,
                        selected = kotlin.math.abs(scale.y - preset) < 0.05f,
                        onClick = { onScale(scale.x, preset) },
                    )
                }
            }

            Spacer(Modifier.height(10.dp))
            TuneRow(
                theme = theme,
                label = "Reset size",
                icon = Icons.Outlined.OpenInFull,
                tint = theme.inkColor.copy(alpha = 0.72f),
                onClick = { onScale(1f, 1f) },
            )
            TuneRow(
                theme = theme,
                label = "Reset position",
                icon = Icons.Outlined.Refresh,
                tint = theme.inkColor.copy(alpha = 0.72f),
                onClick = onResetPosition,
            )
            if (item.removable) {
                TuneRow(
                    theme = theme,
                    label = "Remove widget",
                    icon = Icons.Outlined.Delete,
                    tint = theme.accentColor,
                    onClick = onRemove,
                )
            }
        }
    }
}

@Composable
private fun SectionLabel(text: String, theme: WallpaperTheme) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
        color = theme.inkColor.copy(alpha = 0.6f),
    )
}

@Composable
private fun TuneChip(
    theme: WallpaperTheme,
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Surface(
        modifier = Modifier.clickable(onClick = onClick),
        shape = RoundedCornerShape(50),
        color = if (selected) theme.accentColor else theme.rowColor,
        border = BorderStroke(
            1.dp,
            if (selected) Color.Transparent else theme.inkColor.copy(alpha = 0.12f),
        ),
    ) {
        Text(
            text = label,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
            color = if (selected) theme.containerColor else theme.inkColor,
        )
    }
}

@Composable
private fun TuneRow(
    theme: WallpaperTheme,
    label: String,
    icon: ImageVector,
    tint: Color,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(18.dp),
        )
        Spacer(Modifier.width(10.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
            color = tint,
        )
    }
}

@Composable
private fun DraggableWidget(
    item: CanvasItem,
    theme: WallpaperTheme,
    size: DpSize,
    scaleX: Float,
    scaleY: Float,
    bounds: Rect,
    fraction: Offset,
    editing: Boolean,
    onLongPress: () -> Unit,
    onExitEdit: () -> Unit,
    onRemove: () -> Unit,
    onScale: (Float, Float) -> Unit,
    onPlace: (Offset) -> Unit,
    onTap: () -> Unit,
    onScaleDone: () -> Unit,
    content: @Composable () -> Unit,
) {
    val minX = bounds.left
    val maxX = bounds.right.coerceAtLeast(minX)
    val minY = bounds.top
    val maxY = bounds.bottom.coerceAtLeast(minY)
    val target = Offset(
        minX + (maxX - minX) * fraction.x,
        minY + (maxY - minY) * fraction.y,
    )
    val density = LocalDensity.current
    // Gesture scratch space; read only from pointer callbacks.
    // [0] start width scale, [1] start height scale, [2] start width px,
    // [3] start height px, [4] total dx, [5] total dy.
    val resizeState = remember { FloatArray(6) }
    val scope = rememberCoroutineScope()
    val offset = remember { Animatable(target, Offset.VectorConverter) }
    var dragging by remember { mutableStateOf(false) }
    var resizing by remember { mutableStateOf(false) }

    LaunchedEffect(target) {
        offset.animateTo(
            targetValue = target,
            animationSpec = spring(dampingRatio = 0.5f, stiffness = Spring.StiffnessMediumLow),
        )
    }

    val dragScale by animateFloatAsState(
        targetValue = if (dragging) 1.05f else 1f,
        animationSpec = spring(dampingRatio = 0.36f, stiffness = Spring.StiffnessMediumLow),
        label = "widgetDragScale",
    )
    val wiggle = rememberInfiniteTransition(label = "widgetWiggle")
    val wiggleRotation by wiggle.animateFloat(
        initialValue = -1.2f,
        targetValue = 1.2f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 280, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "widgetWiggleRotation",
    )

    Box(
        modifier = Modifier
            .offset {
                IntOffset(offset.value.x.roundToInt(), offset.value.y.roundToInt())
            }
            .size(size)
            .zIndex(if (dragging || resizing || editing) 2f else 1f)
            .graphicsLayer {
                this.scaleX = dragScale
                this.scaleY = dragScale
                rotationZ = if (editing) wiggleRotation else 0f
            }
            .then(
                if (editing) {
                    Modifier.border(
                        width = 1.5.dp,
                        color = theme.accentColor.copy(alpha = 0.55f),
                        shape = RoundedCornerShape(26.dp),
                    )
                } else {
                    Modifier
                },
            )
            .pointerInput(item, minX, maxX, minY, maxY) {
                detectDragGestures(
                    onDragStart = {
                        // Keep the corner handle usable while editing.
                        if (!resizing) {
                            dragging = true
                            onExitEdit()
                        }
                    },
                    onDrag = { change, dragAmount ->
                        if (resizing) return@detectDragGestures
                        change.consume()
                        val next = Offset(
                            (offset.value.x + dragAmount.x).coerceIn(minX, maxX),
                            (offset.value.y + dragAmount.y).coerceIn(minY, maxY),
                        )
                        scope.launch { offset.snapTo(next) }
                    },
                    onDragEnd = {
                        if (!resizing) {
                            dragging = false
                            onPlace(offset.value)
                        }
                    },
                    onDragCancel = {
                        dragging = false
                        scope.launch {
                            offset.animateTo(
                                targetValue = target,
                                animationSpec = spring(
                                    dampingRatio = 0.5f,
                                    stiffness = Spring.StiffnessMediumLow,
                                ),
                            )
                        }
                    },
                )
            }
            .combinedClickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = { if (editing) onExitEdit() else onTap() },
                onLongClick = onLongPress,
            ),
    ) {
        content()

        if (editing) {
            // Remove badge, top-left so it never fights the resize handle.
            if (item.removable) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .offset(x = (-8).dp, y = (-8).dp)
                        .size(26.dp)
                        .clip(CircleShape)
                        .background(theme.inkColor.copy(alpha = 0.9f))
                        .clickable(onClick = onRemove),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = "Remove widget",
                        tint = theme.containerColor,
                        modifier = Modifier.size(15.dp),
                    )
                }
            }

            // Resize handle, bottom-right.
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .offset(x = 6.dp, y = 6.dp)
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(theme.accentColor)
                    .pointerInput(item) {
                        detectDragGestures(
                            onDragStart = {
                                resizing = true
                                resizeState[0] = scaleX
                                resizeState[1] = scaleY
                                resizeState[2] = with(density) { size.width.toPx() }
                                    .coerceAtLeast(1f)
                                resizeState[3] = with(density) { size.height.toPx() }
                                    .coerceAtLeast(1f)
                                resizeState[4] = 0f
                                resizeState[5] = 0f
                            },
                            onDrag = { change, amount ->
                                change.consume()
                                resizeState[4] += amount.x
                                resizeState[5] += amount.y
                                // Each axis follows its own drag: sideways only widens,
                                // up/down only heightens, diagonal does both.
                                onScale(
                                    resizeState[0] * (1f + resizeState[4] / resizeState[2]),
                                    resizeState[1] * (1f + resizeState[5] / resizeState[3]),
                                )
                            },
                            onDragEnd = {
                                resizing = false
                                onScaleDone()
                            },
                            onDragCancel = {
                                resizing = false
                                onScaleDone()
                            },
                        )
                    },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Outlined.OpenInFull,
                    contentDescription = "Resize widget",
                    tint = theme.containerColor,
                    modifier = Modifier.size(17.dp),
                )
            }
        }
    }
}
