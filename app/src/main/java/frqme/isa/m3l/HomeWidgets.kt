package frqme.isa.m3l

import android.content.Context
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlinx.coroutines.delay

internal enum class HomeWidgetStyle { Digital, Analog }

private const val PREFS_NAME = "m3l_settings"
private const val KEY_HOME_WIDGET = "home_widget"

internal fun loadHomeWidgetStyle(context: Context): HomeWidgetStyle =
    if (context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_HOME_WIDGET, null) == "analog"
    ) {
        HomeWidgetStyle.Analog
    } else {
        HomeWidgetStyle.Digital
    }

internal fun saveHomeWidgetStyle(context: Context, style: HomeWidgetStyle) {
    context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        .edit()
        .putString(KEY_HOME_WIDGET, if (style == HomeWidgetStyle.Analog) "analog" else "digital")
        .apply()
}

internal data class ClockDisplay(
    val hour: String,
    val minute: String,
    val period: String?,
    val weekday: String,
    val day: String,
    val shortDate: String,
    val hourValue: Int,
    val minuteValue: Int,
)

@Composable
internal fun rememberClockDisplay(): ClockDisplay {
    val nowMillis by produceState(initialValue = System.currentTimeMillis()) {
        while (true) {
            delay(1_000L - System.currentTimeMillis() % 1_000L)
            value = System.currentTimeMillis()
        }
    }

    val locale = Locale.getDefault()
    val dateTime = LocalDateTime.ofInstant(Instant.ofEpochMilli(nowMillis), ZoneId.systemDefault())
    val is24Hour = android.text.format.DateFormat.is24HourFormat(LocalContext.current)
    val hourPattern = if (is24Hour) "HH" else "h"

    return ClockDisplay(
        hour = DateTimeFormatter.ofPattern(hourPattern, locale).format(dateTime),
        minute = DateTimeFormatter.ofPattern("mm", locale).format(dateTime),
        period = if (is24Hour) {
            null
        } else {
            DateTimeFormatter.ofPattern("a", locale).format(dateTime)
        },
        weekday = DateTimeFormatter.ofPattern("EEE", locale)
            .format(dateTime)
            .uppercase(locale),
        day = DateTimeFormatter.ofPattern("d", locale).format(dateTime),
        shortDate = DateTimeFormatter.ofPattern("EEE d", locale).format(dateTime),
        hourValue = dateTime.hour,
        minuteValue = dateTime.minute,
    )
}

@Composable
internal fun HomeClockWidget(
    style: HomeWidgetStyle,
    theme: WallpaperTheme,
    modifier: Modifier = Modifier,
    showDateLabel: Boolean = true,
    numberScale: Float = 1f,
) {
    val display = rememberClockDisplay()
    when (style) {
        HomeWidgetStyle.Digital ->
            DigitalClockWidget(display, theme, modifier, showDateLabel, numberScale)
        HomeWidgetStyle.Analog -> AnalogClockWidget(display, theme, modifier)
    }
}

internal val StackedClockFont = FontFamily(
    Font(R.font.plus_jakarta_sans_black, FontWeight.Black),
)

private val StackedClockRotations = listOf(-8f, 6f, -10f, 8f)

@Composable
private fun DigitalClockWidget(
    display: ClockDisplay,
    theme: WallpaperTheme,
    modifier: Modifier = Modifier,
    showDateLabel: Boolean = true,
    numberScale: Float = 1f,
) {
    val colorSpec = MaterialTheme.motionScheme.defaultEffectsSpec<Color>()
    // Lighter lavender/periwinkle and a slightly deeper blue/violet, both pulled
    // from the wallpaper palette so the stack stays Material You.
    val lightTone by animateColorAsState(
        targetValue = lerp(theme.accentColor, theme.rowColor, 0.3f),
        animationSpec = colorSpec,
        label = "digitalLightTone",
    )
    val deepTone by animateColorAsState(
        targetValue = lerp(
            theme.glows.getOrNull(1)?.color ?: theme.accentColor,
            theme.rowColor,
            0.12f,
        ),
        animationSpec = colorSpec,
        label = "digitalDeepTone",
    )
    val labelColor by animateColorAsState(
        targetValue = theme.onWallpaperInk,
        animationSpec = colorSpec,
        label = "digitalLabelColor",
    )
    val labelStyle = MaterialTheme.typography.labelLarge.copy(
        fontFamily = LocalHomeFont.current,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 1.4.sp,
    )
    val numberStyle = MaterialTheme.typography.displayLarge.copy(
        fontFamily = LocalHomeFont.current ?: StackedClockFont,
        fontWeight = FontWeight.Black,
        fontSize = 96.sp * numberScale,
        lineHeight = 82.sp * numberScale,
        letterSpacing = (-4).sp,
        fontFeatureSettings = "tnum",
        textAlign = TextAlign.Center,
    )

    val hourDigits = display.hour.padStart(2, '0')
    val minuteDigits = display.minute.padStart(2, '0')
    val digits = listOf(
        hourDigits[0].toString(),
        hourDigits[1].toString(),
        minuteDigits[0].toString(),
        minuteDigits[1].toString(),
    )
    val digitColors = listOf(lightTone, deepTone, deepTone, lightTone)

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (showDateLabel) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "${display.weekday} ${display.day}",
                    style = labelStyle,
                    color = labelColor.copy(alpha = 0.8f),
                )
                display.period?.let { period ->
                    Text(
                        text = "· $period",
                        modifier = Modifier.padding(start = 6.dp),
                        style = labelStyle,
                        color = labelColor.copy(alpha = 0.5f),
                    )
                }
            }
            Spacer(Modifier.height(2.dp))
        }
        StackedClockDigits(
            digits = digits,
            colors = digitColors,
            style = numberStyle,
        )
    }
}

/**
 * Pixel-style stacked clock: a 2x2 grid of digits that are pulled together
 * with negative gaps and lightly rotated so they interlock.
 */
@Composable
private fun StackedClockDigits(
    digits: List<String>,
    colors: List<Color>,
    style: TextStyle,
) {
    Layout(
        content = {
            digits.forEachIndexed { index, digit ->
                Text(
                    text = digit,
                    style = style,
                    color = colors[index],
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.graphicsLayer {
                        rotationZ = StackedClockRotations[index]
                    },
                )
            }
        },
    ) { measurables, constraints ->
        val placeables = measurables.map { it.measure(constraints.copy(minWidth = 0, minHeight = 0)) }
        val overlapX = (placeables[0].width * 0.1f).toInt()
        val overlapY = (placeables[0].height * 0.32f).toInt()

        val topRowWidth = (placeables[0].width + placeables[1].width - overlapX)
        val bottomRowWidth = (placeables[2].width + placeables[3].width - overlapX)
        val width = maxOf(topRowWidth, bottomRowWidth)
        val height = placeables[0].height + placeables[1].height - overlapY

        layout(width, height) {
            val topLeft = (width - topRowWidth) / 2
            val bottomLeft = (width - bottomRowWidth) / 2
            placeables[0].placeRelative(topLeft, 0)
            placeables[1].placeRelative(topLeft + placeables[0].width - overlapX, 0)
            placeables[2].placeRelative(bottomLeft, placeables[0].height - overlapY)
            placeables[3].placeRelative(
                bottomLeft + placeables[2].width - overlapX,
                placeables[1].height - overlapY,
            )
        }
    }
}

@Composable
private fun AnalogClockWidget(
    display: ClockDisplay,
    theme: WallpaperTheme,
    modifier: Modifier = Modifier,
) {
    val colorSpec = MaterialTheme.motionScheme.defaultEffectsSpec<Color>()
    val containerColor by animateColorAsState(
        targetValue = theme.containerColor,
        animationSpec = colorSpec,
        label = "analogClockContainer",
    )
    val inkColor by animateColorAsState(
        targetValue = theme.inkColor,
        animationSpec = colorSpec,
        label = "analogClockInk",
    )
    val accentColor by animateColorAsState(
        targetValue = theme.accentColor,
        animationSpec = colorSpec,
        label = "analogClockAccent",
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(232.dp),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val center = Offset(size.width / 2f, size.height / 2f + 4.dp.toPx())
            val radius = size.minDimension * 0.45f

            drawPath(
                path = scallopedCirclePath(center, radius),
                color = containerColor,
            )

            val hourAngle = ((display.hourValue % 12) + display.minuteValue / 60f) * 30f - 90f
            val minuteAngle = display.minuteValue * 6f - 90f
            val handWidth = 13.dp.toPx()

            drawLine(
                color = inkColor,
                start = center,
                end = pointOnCircle(center, radius * 0.42f, hourAngle),
                strokeWidth = handWidth,
                cap = StrokeCap.Round,
            )
            drawLine(
                color = accentColor,
                start = center,
                end = pointOnCircle(center, radius * 0.58f, minuteAngle),
                strokeWidth = handWidth,
                cap = StrokeCap.Round,
            )
            drawCircle(color = accentColor, radius = 6.dp.toPx(), center = center)
            drawCircle(
                color = inkColor.copy(alpha = 0.14f),
                radius = 6.dp.toPx(),
                center = Offset(center.x, center.y + radius * 0.72f),
            )
        }

        Text(
            text = display.shortDate,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 34.dp),
            style = MaterialTheme.typography.titleMedium.copy(
                fontWeight = FontWeight.Medium,
            ),
            color = inkColor,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun WidgetPickerSheet(
    theme: WallpaperTheme,
    selected: HomeWidgetStyle,
    enabledWidgets: Set<HomeWidgetId>,
    onSelect: (HomeWidgetStyle) -> Unit,
    onToggleWidget: (HomeWidgetId, Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = theme.containerColor,
        contentColor = theme.inkColor,
        scrimColor = Color.Black.copy(alpha = 0.32f),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp)
                .padding(bottom = 24.dp),
        ) {
            Text(
                text = "Widgets",
                style = MaterialTheme.typography.headlineSmall,
                color = theme.inkColor,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "Built-in widgets that take their colors from your wallpaper.",
                style = MaterialTheme.typography.bodyMedium,
                color = theme.inkColor.copy(alpha = 0.65f),
            )

            Spacer(Modifier.height(20.dp))

            WidgetOption(
                label = "Digital clock",
                description = "Stacked hour and minute with the date",
                style = HomeWidgetStyle.Digital,
                theme = theme,
                selected = selected == HomeWidgetStyle.Digital,
                onClick = { onSelect(HomeWidgetStyle.Digital) },
            )

            Spacer(Modifier.height(8.dp))

            WidgetOption(
                label = "Analog clock",
                description = "A scalloped face with live hands",
                style = HomeWidgetStyle.Analog,
                theme = theme,
                selected = selected == HomeWidgetStyle.Analog,
                onClick = { onSelect(HomeWidgetStyle.Analog) },
            )

            Spacer(Modifier.height(24.dp))

            Text(
                text = "Home widgets",
                style = MaterialTheme.typography.titleMedium,
                color = theme.inkColor,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = "Add colour-tinted widgets to your home screen.",
                style = MaterialTheme.typography.bodySmall,
                color = theme.inkColor.copy(alpha = 0.6f),
            )
            Spacer(Modifier.height(10.dp))

            HomeWidgetId.entries.forEach { widget ->
                WidgetToggle(
                    widget = widget,
                    theme = theme,
                    enabled = widget in enabledWidgets,
                    onToggle = { onToggleWidget(widget, it) },
                )
                Spacer(Modifier.height(8.dp))
            }
        }
    }
}

@Composable
private fun WidgetToggle(
    widget: HomeWidgetId,
    theme: WallpaperTheme,
    enabled: Boolean,
    onToggle: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(theme.rowColor.copy(alpha = 0.55f))
            .clickable { onToggle(!enabled) }
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = widget.label,
                style = MaterialTheme.typography.titleSmall,
                color = theme.inkColor,
            )
            Text(
                text = widget.description,
                style = MaterialTheme.typography.bodySmall,
                color = theme.inkColor.copy(alpha = 0.6f),
                maxLines = 2,
            )
        }
        Spacer(Modifier.width(12.dp))
        Switch(
            checked = enabled,
            onCheckedChange = onToggle,
            colors = SwitchDefaults.colors(
                checkedThumbColor = theme.containerColor,
                checkedTrackColor = theme.accentColor,
                uncheckedThumbColor = theme.rowColor,
                uncheckedTrackColor = theme.inkColor.copy(alpha = 0.18f),
                uncheckedBorderColor = theme.inkColor.copy(alpha = 0.24f),
            ),
        )
    }
}

@Composable
private fun WidgetOption(
    label: String,
    description: String,
    style: HomeWidgetStyle,
    theme: WallpaperTheme,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(20.dp)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(
                if (selected) {
                    theme.accentColor.copy(alpha = 0.14f)
                } else {
                    theme.rowColor.copy(alpha = 0.55f)
                },
            )
            .then(
                if (selected) {
                    Modifier.border(
                        border = BorderStroke(1.dp, theme.accentColor.copy(alpha = 0.4f)),
                        shape = shape,
                    )
                } else {
                    Modifier
                },
            )
            .clickable(onClick = onClick)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        WidgetPreview(style = style, theme = theme, modifier = Modifier.size(72.dp))
        Spacer(Modifier.width(16.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                style = MaterialTheme.typography.titleMedium,
                color = theme.inkColor,
            )
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = theme.inkColor.copy(alpha = 0.65f),
                maxLines = 2,
            )
        }
        RadioButton(
            selected = selected,
            onClick = onClick,
            colors = RadioButtonDefaults.colors(
                selectedColor = theme.accentColor,
                unselectedColor = theme.inkColor.copy(alpha = 0.4f),
            ),
        )
    }
}

@Composable
private fun WidgetPreview(
    style: HomeWidgetStyle,
    theme: WallpaperTheme,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(theme.base.last()),
        contentAlignment = Alignment.Center,
    ) {
        when (style) {
            HomeWidgetStyle.Digital -> {
                val miniStyle = MaterialTheme.typography.titleMedium.copy(
                    fontFamily = StackedClockFont,
                    fontWeight = FontWeight.Black,
                    fontSize = 17.sp,
                    lineHeight = 15.sp,
                )
                val light = lerp(theme.accentColor, theme.rowColor, 0.3f)
                val deep = lerp(
                    theme.glows.getOrNull(1)?.color ?: theme.accentColor,
                    theme.rowColor,
                    0.12f,
                )
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Row {
                        MiniDigit("1", light, -8f, miniStyle)
                        MiniDigit("2", deep, 6f, miniStyle)
                    }
                    Row(modifier = Modifier.offset(y = (-5).dp)) {
                        MiniDigit("5", deep, -10f, miniStyle)
                        MiniDigit("7", light, 8f, miniStyle)
                    }
                }
            }

            HomeWidgetStyle.Analog -> {
                Canvas(Modifier.size(56.dp)) {
                    val clockCenter = center
                    val radius = size.minDimension * 0.46f
                    drawPath(
                        path = scallopedCirclePath(clockCenter, radius),
                        color = theme.rowColor,
                    )
                    drawLine(
                        color = theme.inkColor,
                        start = clockCenter,
                        end = pointOnCircle(clockCenter, radius * 0.45f, -60f),
                        strokeWidth = 4.dp.toPx(),
                        cap = StrokeCap.Round,
                    )
                    drawLine(
                        color = theme.accentColor,
                        start = clockCenter,
                        end = pointOnCircle(clockCenter, radius * 0.62f, 30f),
                        strokeWidth = 4.dp.toPx(),
                        cap = StrokeCap.Round,
                    )
                    drawCircle(
                        color = theme.accentColor,
                        radius = 2.5.dp.toPx(),
                        center = clockCenter,
                    )
                }
            }
        }
    }
}

@Composable
private fun MiniDigit(
    text: String,
    color: Color,
    rotation: Float,
    style: TextStyle,
) {
    Text(
        text = text,
        style = style,
        color = color,
        modifier = Modifier.graphicsLayer { rotationZ = rotation },
    )
}

internal val WallpaperTheme.onWallpaperInk: Color
    get() = if (base.first().luminance() > 0.55f) inkColor else rowColor

internal fun scallopedCirclePath(
    center: Offset,
    radius: Float,
    lobes: Int = 12,
    depth: Float = 0.055f,
): Path {
    val path = Path()
    val steps = 240
    for (step in 0..steps) {
        val angle = step / steps.toFloat() * 2f * PI.toFloat()
        val wobble = radius * (1f + depth * sin(lobes * angle))
        val x = center.x + cos(angle) * wobble
        val y = center.y + sin(angle) * wobble
        if (step == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    path.close()
    return path
}

private fun pointOnCircle(center: Offset, radius: Float, degrees: Float): Offset {
    val radians = degrees * PI.toFloat() / 180f
    return Offset(
        x = center.x + cos(radians) * radius,
        y = center.y + sin(radians) * radius,
    )
}
