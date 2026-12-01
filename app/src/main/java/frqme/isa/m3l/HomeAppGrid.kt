package frqme.isa.m3l

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.changedToUp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

@Composable
internal fun HomeAppGrid(
    items: List<HomeItem>,
    apps: List<AppInfo>,
    theme: WallpaperTheme,
    useThemedIcons: Boolean,
    dropActive: Boolean,
    hoverIndex: Int,
    dragSourceSlot: Int,
    onAppClick: (String) -> Unit,
    onFolderClick: (HomeItem.Folder, Int, Rect) -> Unit,
    onItemDragStart: (AppInfo, Int, Offset) -> Unit,
    onItemDragMove: (Offset) -> Unit,
    onItemDragEnd: (Offset) -> Unit,
    onBounds: (Rect) -> Unit,
    modifier: Modifier = Modifier,
    pageOffset: Int = 0,
) {
    val appByPackage = remember(apps) { apps.associateBy { it.packageName } }
    val iconBackground = theme.rowColor.toArgb()
    // Themed icons stay monochrome: a neutral ink glyph, never the accent hue.
    val iconForeground = theme.inkColor.toArgb()
    // Slot state is global across pages; this grid only renders a single page.
    val localHoverIndex = hoverIndex - pageOffset
    val localDragSourceSlot = dragSourceSlot - pageOffset

    Column(
        modifier = modifier
            .fillMaxWidth()
            .onGloballyPositioned { onBounds(it.boundsInWindow(clipBounds = false)) },
    ) {
        repeat(HOME_PAGE_ROWS) { row ->
            Row(modifier = Modifier.fillMaxWidth()) {
                repeat(HOME_PAGE_COLUMNS) { col ->
                    val index = row * HOME_PAGE_COLUMNS + col
                    val item = items.getOrNull(index) ?: HomeItem.Empty
                    val highlighted = dropActive &&
                        index == localHoverIndex &&
                        index != localDragSourceSlot
                    val sourceSlot = dropActive && index == localDragSourceSlot
                    val acceptScale by animateFloatAsState(
                        targetValue = if (highlighted && item !is HomeItem.Empty) 1.14f else 1f,
                        animationSpec = spring(
                            dampingRatio = 0.6f,
                            stiffness = Spring.StiffnessMediumLow,
                        ),
                        label = "acceptScale",
                    )

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(88.dp)
                            .then(
                                if (highlighted) {
                                    Modifier
                                        .clip(RoundedCornerShape(18.dp))
                                        .background(theme.accentColor.copy(alpha = 0.2f))
                                } else {
                                    Modifier
                                },
                            )
                            .alpha(if (sourceSlot) 0.25f else 1f),
                        contentAlignment = Alignment.TopCenter,
                    ) {
                        when (item) {
                            HomeItem.Empty -> {
                                if (dropActive) {
                                    Box(
                                        modifier = Modifier
                                            .size(64.dp, 68.dp)
                                            .clip(RoundedCornerShape(18.dp))
                                            .background(
                                                if (highlighted) {
                                                    theme.accentColor.copy(alpha = 0.42f)
                                                } else {
                                                    theme.rowColor.copy(alpha = 0.22f)
                                                },
                                            ),
                                    )
                                }
                            }

                            is HomeItem.App -> {
                                val app = appByPackage[item.packageName]
                                if (app != null) {
                                    HomeAppTile(
                                        app = app,
                                        useThemedIcons = useThemedIcons,
                                        iconBackground = iconBackground,
                                        iconForeground = iconForeground,
                                        inkColor = theme.inkColor,
                                        modifier = Modifier.graphicsLayer {
                                            scaleX = acceptScale
                                            scaleY = acceptScale
                                        },
                                        gesture = rememberAppIconGesture(
                                            key = app.packageName,
                                            onClick = { onAppClick(app.packageName) },
                                            onDragStart = { position ->
                                                onItemDragStart(app, pageOffset + index, position)
                                            },
                                            onDragMove = onItemDragMove,
                                            onDragEnd = onItemDragEnd,
                                        ),
                                    )
                                }
                            }

                            is HomeItem.Folder -> {
                                var tileBounds by remember { mutableStateOf(Rect.Zero) }
                                FolderTile(
                                    folder = item,
                                    appByPackage = appByPackage,
                                    theme = theme,
                                    useThemedIcons = useThemedIcons,
                                    modifier = Modifier
                                        .graphicsLayer {
                                            scaleX = acceptScale
                                            scaleY = acceptScale
                                        }
                                        .onGloballyPositioned {
                                            tileBounds = it.boundsInWindow(clipBounds = false)
                                        },
                                    onClick = { onFolderClick(item, pageOffset + index, tileBounds) },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Tap launches, holding past the long-press timeout lifts the icon into a drag.
 * Positions are reported in window coordinates so the overlay preview can follow
 * the finger across the whole screen.
 */
@Composable
internal fun rememberAppIconGesture(
    key: Any?,
    onClick: () -> Unit,
    onDragStart: (Offset) -> Unit,
    onDragMove: (Offset) -> Unit,
    onDragEnd: (Offset) -> Unit,
): Modifier {
    val haptics = LocalHapticFeedback.current
    val density = LocalDensity.current
    val touchSlop = with(density) { 8.dp.toPx() }
    var coordinates by remember { mutableStateOf<LayoutCoordinates?>(null) }
    val currentOnClick by rememberUpdatedState(onClick)
    val currentOnDragStart by rememberUpdatedState(onDragStart)
    val currentOnDragMove by rememberUpdatedState(onDragMove)
    val currentOnDragEnd by rememberUpdatedState(onDragEnd)
    // A small, springy squash on touch: the icon leans into the finger and
    // bounces back when it lifts.
    val pressScale = remember { Animatable(1f) }
    val pressScope = rememberCoroutineScope()
    fun press() {
        pressScope.launch {
            pressScale.animateTo(0.86f, spring(dampingRatio = 0.4f, stiffness = Spring.StiffnessHigh))
        }
    }
    fun release() {
        pressScope.launch {
            pressScale.animateTo(1f, spring(dampingRatio = 0.3f, stiffness = Spring.StiffnessMedium))
        }
    }

    return Modifier
        .onGloballyPositioned { coordinates = it }
        .graphicsLayer {
            scaleX = pressScale.value
            scaleY = pressScale.value
        }
        .pointerInput(key) {
            awaitPointerEventScope {
                while (true) {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    press()
                    val start = down.position
                    var lastWindowPosition = coordinates?.localToWindow(start) ?: start
                    var tapped = false
                    val held = withTimeoutOrNull(300L) {
                        while (true) {
                            val change = awaitPointerEvent(PointerEventPass.Main)
                                .changes.firstOrNull { it.id == down.id }
                                ?: return@withTimeoutOrNull
                            lastWindowPosition = coordinates
                                ?.localToWindow(change.position)
                                ?: change.position
                            if (change.changedToUp()) {
                                tapped = true
                                return@withTimeoutOrNull
                            }
                            if ((change.position - start).getDistance() > touchSlop) {
                                return@withTimeoutOrNull
                            }
                        }
                    } == null
                    release()
                    if (tapped) {
                        currentOnClick()
                        continue
                    }
                    if (!held) continue

                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    currentOnDragStart(lastWindowPosition)
                    while (true) {
                        val change = awaitPointerEvent(PointerEventPass.Main)
                            .changes.firstOrNull { it.id == down.id }
                            ?: break
                        lastWindowPosition = coordinates
                            ?.localToWindow(change.position)
                            ?: change.position
                        val isUp = change.changedToUp()
                        change.consume()
                        currentOnDragMove(lastWindowPosition)
                        if (isUp) {
                            currentOnDragEnd(lastWindowPosition)
                            break
                        }
                    }
                }
            }
        }
}

@Composable
private fun HomeAppTile(
    app: AppInfo,
    useThemedIcons: Boolean,
    iconBackground: Int,
    iconForeground: Int,
    inkColor: Color,
    modifier: Modifier = Modifier,
    gesture: Modifier = Modifier,
) {
    Column(
        modifier = modifier.then(gesture),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        AppIconImage(
            app = app,
            useThemedIcons = useThemedIcons,
            themedBackground = iconBackground,
            themedForeground = iconForeground,
            modifier = Modifier.size(48.dp),
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = app.label,
            color = inkColor,
            fontFamily = LocalHomeFont.current,
            fontSize = 11.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun FolderTile(
    folder: HomeItem.Folder,
    appByPackage: Map<String, AppInfo>,
    theme: WallpaperTheme,
    useThemedIcons: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Column(
        modifier = modifier.clickable(
            onClickLabel = "Open ${folder.name}",
            onClick = onClick,
        ),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        FolderPreview(
            folder = folder,
            appByPackage = appByPackage,
            theme = theme,
            useThemedIcons = useThemedIcons,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = folder.name,
            color = theme.inkColor,
            fontFamily = LocalHomeFont.current,
            fontSize = 11.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )
    }
}

/**
 * Launcher3-style folder glyph: a circular preview holding up to four mini icons
 * in a 2x2 arrangement, clipped by the circle.
 */
@Composable
internal fun FolderPreview(
    folder: HomeItem.Folder,
    appByPackage: Map<String, AppInfo>,
    theme: WallpaperTheme,
    useThemedIcons: Boolean,
) {
    val iconBackground = theme.rowColor.toArgb()
    // Themed icons stay monochrome: a neutral ink glyph, never the accent hue.
    val iconForeground = theme.inkColor.toArgb()
    val previewApps = remember(folder.packageNames, appByPackage) {
        folder.packageNames.mapNotNull { appByPackage[it] }.take(4)
    }

    Box(
        modifier = Modifier
            .size(52.dp)
            .clip(LocalIconShape.current)
            .background(theme.rowColor.copy(alpha = 0.88f)),
        contentAlignment = Alignment.Center,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
            repeat(2) { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(1.dp)) {
                    repeat(2) { col ->
                        val app = previewApps.getOrNull(row * 2 + col)
                        if (app == null) {
                            Spacer(Modifier.size(22.dp))
                        } else {
                            AppIconImage(
                                app = app,
                                useThemedIcons = useThemedIcons,
                                themedBackground = iconBackground,
                                themedForeground = iconForeground,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun AppIconImage(
    app: AppInfo,
    useThemedIcons: Boolean,
    themedBackground: Int,
    themedForeground: Int,
    modifier: Modifier = Modifier,
) {
    val icon = remember(app.icon, useThemedIcons, themedBackground, themedForeground) {
        if (useThemedIcons) {
            app.icon.asThemedIcon(themedBackground, themedForeground)
        } else {
            app.icon
        }
    }
    // Draw unmasked, then clip to the shape chosen in Wallpaper & style.
    val image = remember(icon) { icon.toShapedIconBitmap().asImageBitmap() }

    Image(
        bitmap = image,
        contentDescription = null,
        modifier = modifier.clip(LocalIconShape.current),
    )
}

@Composable
internal fun DraggingAppPreview(
    app: AppInfo,
    position: Offset,
    theme: WallpaperTheme,
    useThemedIcons: Boolean,
) {
    val density = LocalDensity.current
    val iconBackground = theme.rowColor.toArgb()
    // Themed icons stay monochrome: a neutral ink glyph, never the accent hue.
    val iconForeground = theme.inkColor.toArgb()
    val halfWidth = with(density) { 36.dp.toPx() }
    val topOffset = with(density) { 24.dp.toPx() }

    Box(
        modifier = Modifier.offset {
            androidx.compose.ui.unit.IntOffset(
                (position.x - halfWidth).roundToInt(),
                (position.y - topOffset).roundToInt(),
            )
        },
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            AppIconImage(
                app = app,
                useThemedIcons = useThemedIcons,
                themedBackground = iconBackground,
                themedForeground = iconForeground,
                modifier = Modifier.size(56.dp),
            )
            Text(
                text = app.label,
                color = theme.inkColor,
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
            )
        }
    }
}
