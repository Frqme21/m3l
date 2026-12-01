package frqme.isa.m3l

import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetHostView
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.ComponentName
import android.content.Context
import android.os.Bundle
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.OpenInFull
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChangeIgnoreConsumed
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.zIndex
import kotlin.math.roundToInt
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONArray
import org.json.JSONObject

// ---------------------------------------------------------------------------
// Hosting third-party Android widgets
// ---------------------------------------------------------------------------

private const val KEY_SYSTEM_WIDGETS = "system_widgets"
private const val KEY_SYSTEM_WIDGETS_REMOVED = "system_widgets_removed"
private const val SYSTEM_WIDGET_HOST_ID = 0x4D334C31

internal const val MinSystemWidgetWidth = 110f
internal const val MinSystemWidgetHeight = 60f
private const val SystemWidgetSizeStep = 10f

/** One home-screen slot occupied by a bound Android app widget. */
internal data class SystemWidgetPlacement(
    val appWidgetId: Int,
    val provider: String,
    val fractionX: Float,
    val fractionY: Float,
    val widthDp: Float,
    val heightDp: Float,
)

/** The single host shared by the whole launcher. */
internal object SystemWidgetHost {
    private var host: AppWidgetHost? = null

    fun get(context: Context): AppWidgetHost =
        host ?: AppWidgetHost(context.applicationContext, SYSTEM_WIDGET_HOST_ID).also {
            it.startListening()
            host = it
        }
}

internal fun loadSystemWidgets(context: Context): List<SystemWidgetPlacement> {
    val raw = context.getSharedPreferences(PREFS_WIDGETS, Context.MODE_PRIVATE)
        .getString(KEY_SYSTEM_WIDGETS, null) ?: return emptyList()
    return runCatching {
        val array = JSONArray(raw)
        buildList {
            for (index in 0 until array.length()) {
                val item = array.getJSONObject(index)
                add(
                    SystemWidgetPlacement(
                        appWidgetId = item.getInt("id"),
                        provider = item.getString("provider"),
                        fractionX = item.getDouble("x").toFloat(),
                        fractionY = item.getDouble("y").toFloat(),
                        widthDp = item.getDouble("w").toFloat(),
                        heightDp = item.getDouble("h").toFloat(),
                    ),
                )
            }
        }
    }.getOrDefault(emptyList())
}

internal fun saveSystemWidgets(context: Context, widgets: List<SystemWidgetPlacement>) {
    val array = JSONArray()
    widgets.forEach { widget ->
        array.put(
            JSONObject()
                .put("id", widget.appWidgetId)
                .put("provider", widget.provider)
                .put("x", widget.fractionX.toDouble())
                .put("y", widget.fractionY.toDouble())
                .put("w", widget.widthDp.toDouble())
                .put("h", widget.heightDp.toDouble()),
        )
    }
    context.getSharedPreferences(PREFS_WIDGETS, Context.MODE_PRIVATE)
        .edit()
        .putString(KEY_SYSTEM_WIDGETS, array.toString())
        .apply()
}

/** Host ids whose widgets disappeared while the process was not running. */
internal fun loadRemovedSystemWidgetIds(context: Context): Set<Int> {
    val raw = context.getSharedPreferences(PREFS_WIDGETS, Context.MODE_PRIVATE)
        .getString(KEY_SYSTEM_WIDGETS_REMOVED, null) ?: return emptySet()
    return raw.split(',').mapNotNull { it.toIntOrNull() }.toSet()
}

internal fun saveRemovedSystemWidgetIds(context: Context, ids: Set<Int>) {
    context.getSharedPreferences(PREFS_WIDGETS, Context.MODE_PRIVATE)
        .edit()
        .putString(KEY_SYSTEM_WIDGETS_REMOVED, ids.joinToString(","))
        .apply()
}

/** App widget providers installed on the device, ready for the picker. */
internal fun installedSystemWidgetProviders(context: Context): List<AppWidgetProviderInfo> =
    runCatching {
        AppWidgetManager.getInstance(context).installedProviders
            .distinctBy { it.provider }
            .sortedBy { it.loadLabel(context.packageManager).toString().lowercase() }
    }.getOrDefault(emptyList())

/** Number of home grid cells a widget wants, used for its initial size. */
internal fun defaultSystemWidgetSize(info: AppWidgetProviderInfo): Pair<Float, Float> {
    val width = info.minWidth.coerceIn(
        MinSystemWidgetWidth.roundToInt(),
        320,
    ).toFloat()
    val height = info.minHeight.coerceIn(
        MinSystemWidgetHeight.roundToInt(),
        260,
    ).toFloat()
    return width to height
}

/**
 * Draws the bound Android widgets on the home canvas. In normal mode taps go
 * straight to the widget; long-press enters edit mode for moving, resizing and
 * removing, matching the built-in floating widgets.
 */
@Composable
internal fun SystemWidgetsLayer(
    theme: WallpaperTheme,
    widgets: List<SystemWidgetPlacement>,
    onUpdate: (SystemWidgetPlacement) -> Unit,
    onRemove: (SystemWidgetPlacement) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (widgets.isEmpty()) return
    val context = LocalContext.current
    val density = LocalDensity.current
    val haptics = LocalHapticFeedback.current
    val manager = remember { AppWidgetManager.getInstance(context) }
    var editingId by remember { mutableIntStateOf(-1) }
    val installed = remember(widgets) {
        runCatching { manager.installedProviders }.getOrDefault(emptyList())
    }

    LaunchedEffect(widgets) {
        if (widgets.none { it.appWidgetId == editingId }) editingId = -1
    }

    BoxWithConstraints(modifier = modifier) {
        val canvasWidth = constraints.maxWidth.toFloat()
        val canvasHeight = constraints.maxHeight.toFloat()
        val marginPx = with(density) { 12.dp.toPx() }
        val reservedBottomPx = with(density) { 120.dp.toPx() }
        val topPx = WindowInsets.statusBars.getTop(density) + with(density) { 8.dp.toPx() }
        val bottomEdgePx = canvasHeight - WindowInsets.navigationBars.getBottom(density) -
            reservedBottomPx
        val maxWidthDp = with(density) { (canvasWidth - marginPx * 2).toDp().value }
        val maxHeightDp = with(density) { (bottomEdgePx - topPx).toDp().value }

        if (editingId != -1) {
            // Tapping the wallpaper leaves edit mode.
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(editingId) {
                        detectTapGestures { editingId = -1 }
                    },
            )
        }

        widgets.forEach { placement ->
            val info = manager.getAppWidgetInfo(placement.appWidgetId)
                ?: ComponentName.unflattenFromString(placement.provider)?.let { provider ->
                    installed.firstOrNull { it.provider == provider }
                }
            if (info == null) return@forEach

            val widthDp = placement.widthDp.coerceIn(MinSystemWidgetWidth, maxWidthDp)
            val heightDp = placement.heightDp.coerceIn(MinSystemWidgetHeight, maxHeightDp)
            val widthPx = with(density) { widthDp.dp.toPx() }
            val heightPx = with(density) { heightDp.dp.toPx() }
            val bounds = Rect(
                marginPx,
                topPx,
                (canvasWidth - widthPx - marginPx).coerceAtLeast(marginPx),
                (bottomEdgePx - heightPx).coerceAtLeast(topPx),
            )

            PlacedSystemWidget(
                placement = placement,
                info = info,
                theme = theme,
                editing = editingId == placement.appWidgetId,
                bounds = bounds,
                maxWidthDp = maxWidthDp,
                maxHeightDp = maxHeightDp,
                onEdit = {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    editingId = placement.appWidgetId
                },
                onExitEdit = {
                    if (editingId == placement.appWidgetId) editingId = -1
                },
                onMove = { desired ->
                    val fractionX = if (bounds.right > bounds.left) {
                        ((desired.x - bounds.left) / (bounds.right - bounds.left))
                            .coerceIn(0f, 1f)
                    } else {
                        0f
                    }
                    val fractionY = if (bounds.bottom > bounds.top) {
                        ((desired.y - bounds.top) / (bounds.bottom - bounds.top))
                            .coerceIn(0f, 1f)
                    } else {
                        0f
                    }
                    onUpdate(
                        placement.copy(fractionX = fractionX, fractionY = fractionY),
                    )
                },
                onResize = { newWidth, newHeight ->
                    onUpdate(
                        placement.copy(
                            widthDp = newWidth.coerceIn(MinSystemWidgetWidth, maxWidthDp),
                            heightDp = newHeight.coerceIn(MinSystemWidgetHeight, maxHeightDp),
                        ),
                    )
                },
                onRemove = { onRemove(placement) },
            )
        }
    }
}

@Composable
private fun PlacedSystemWidget(
    placement: SystemWidgetPlacement,
    info: AppWidgetProviderInfo,
    theme: WallpaperTheme,
    editing: Boolean,
    bounds: Rect,
    maxWidthDp: Float,
    maxHeightDp: Float,
    onEdit: () -> Unit,
    onExitEdit: () -> Unit,
    onMove: (Offset) -> Unit,
    onResize: (Float, Float) -> Unit,
    onRemove: () -> Unit,
) {
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val target = Offset(
        bounds.left + (bounds.right - bounds.left) * placement.fractionX,
        bounds.top + (bounds.bottom - bounds.top) * placement.fractionY,
    )
    val offset = remember { Animatable(target, Offset.VectorConverter) }
    var dragging by remember { mutableStateOf(false) }
    var resizing by remember { mutableStateOf(false) }
    var liveWidth by remember(placement.appWidgetId) { mutableStateOf(placement.widthDp) }
    var liveHeight by remember(placement.appWidgetId) { mutableStateOf(placement.heightDp) }

    LaunchedEffect(target) {
        offset.animateTo(
            targetValue = target,
            animationSpec = spring(dampingRatio = 0.5f, stiffness = Spring.StiffnessMediumLow),
        )
    }

    val shownWidth = if (resizing) liveWidth else placement.widthDp
    val shownHeight = if (resizing) liveHeight else placement.heightDp

    Box(
        modifier = Modifier
            .offset {
                IntOffset(offset.value.x.roundToInt(), offset.value.y.roundToInt())
            }
            .size(shownWidth.dp, shownHeight.dp)
            .zIndex(if (dragging || resizing || editing) 3f else 1f)
            .graphicsLayer {
                if (dragging || resizing) {
                    scaleX = 1.02f
                    scaleY = 1.02f
                }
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
            .then(
                if (editing) {
                    Modifier
                } else {
                    // Watch for a long press without taking taps away from the widget.
                    Modifier.systemWidgetLongPress(onLongPress = onEdit)
                },
            ),
    ) {
        AndroidView(
            factory = { ctx ->
                SystemWidgetHost.get(ctx).createView(ctx, placement.appWidgetId, info)
                    ?: AppWidgetHostView(ctx).apply {
                        setAppWidget(placement.appWidgetId, info)
                    }
            },
            update = { view ->
                view.updateAppWidgetOptions(
                    systemWidgetOptions(shownWidth, shownHeight),
                )
            },
            modifier = Modifier.fillMaxSize(),
        )

        if (editing) {
            // Edit mode: the whole surface drags, so the widget itself stays put.
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(placement.appWidgetId, shownWidth, shownHeight) {
                        detectDragGestures(
                            onDragStart = {
                                dragging = true
                                scope.launch { offset.snapTo(offset.value) }
                            },
                            onDrag = { change, dragAmount ->
                                change.consume()
                                scope.launch {
                                    offset.snapTo(
                                        Offset(
                                            (offset.value.x + dragAmount.x)
                                                .coerceIn(bounds.left, bounds.right),
                                            (offset.value.y + dragAmount.y)
                                                .coerceIn(bounds.top, bounds.bottom),
                                        ),
                                    )
                                }
                            },
                            onDragEnd = {
                                dragging = false
                                onMove(offset.value)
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
                    },
            )

            Box(
                modifier = Modifier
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

            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .offset(x = 6.dp, y = 6.dp)
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(theme.accentColor)
                    .pointerInput(placement.appWidgetId) {
                        var startWidth = placement.widthDp
                        var startHeight = placement.heightDp
                        var totalX = 0f
                        var totalY = 0f
                        detectDragGestures(
                            onDragStart = {
                                resizing = true
                                startWidth = placement.widthDp
                                startHeight = placement.heightDp
                                liveWidth = placement.widthDp
                                liveHeight = placement.heightDp
                                totalX = 0f
                                totalY = 0f
                            },
                            onDrag = { change, amount ->
                                change.consume()
                                totalX += amount.x
                                totalY += amount.y
                                val deltaDpX = with(density) { totalX.toDp().value }
                                val deltaDpY = with(density) { totalY.toDp().value }
                                liveWidth = snapSystemWidgetSize(
                                    startWidth + deltaDpX,
                                    MinSystemWidgetWidth,
                                    maxWidthDp,
                                )
                                liveHeight = snapSystemWidgetSize(
                                    startHeight + deltaDpY,
                                    MinSystemWidgetHeight,
                                    maxHeightDp,
                                )
                            },
                            onDragEnd = {
                                resizing = false
                                onResize(liveWidth, liveHeight)
                            },
                            onDragCancel = {
                                resizing = false
                                onResize(liveWidth, liveHeight)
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

private fun snapSystemWidgetSize(value: Float, min: Float, max: Float): Float =
    ((value / SystemWidgetSizeStep).roundToInt() * SystemWidgetSizeStep)
        .coerceIn(min, max)

private fun systemWidgetOptions(widthDp: Float, heightDp: Float): Bundle = Bundle().apply {
    val width = widthDp.roundToInt()
    val height = heightDp.roundToInt()
    putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, width)
    putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, height)
    putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, width)
    putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, height)
    putInt(
        AppWidgetManager.OPTION_APPWIDGET_HOST_CATEGORY,
        AppWidgetProviderInfo.WIDGET_CATEGORY_HOME_SCREEN,
    )
}

/**
 * Long-press detection that watches the gesture but never consumes it, so the
 * hosted widget keeps receiving taps, scrolls and its own clicks.
 */
@Composable
private fun Modifier.systemWidgetLongPress(onLongPress: () -> Unit): Modifier {
    val currentOnLongPress by rememberUpdatedState(onLongPress)
    return pointerInput(Unit) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            val held = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
                var still = true
                while (still) {
                    val event = awaitPointerEvent(PointerEventPass.Main)
                    val change = event.changes.firstOrNull { it.id == down.id }
                    if (change == null || !change.pressed) {
                        still = false
                    } else if (
                        change.positionChangeIgnoreConsumed().getDistance() >
                        viewConfiguration.touchSlop
                    ) {
                        still = false
                    }
                }
                false
            }
            // A timeout means the finger stayed put long enough.
            if (held == null) {
                currentOnLongPress()
                // Swallow the rest of this gesture so the widget ignores the lift.
                var released = false
                while (!released) {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    event.changes.forEach { it.consume() }
                    released = event.changes.none { it.pressed }
                }
            }
        }
    }
}
