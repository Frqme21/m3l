package frqme.isa.m3l

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.Drawable
import android.net.Uri
import android.provider.Settings
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.AnchoredDraggableState
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.changedToUp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChangeIgnoreConsumed
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlin.math.abs

@Composable
internal fun AppDrawer(
    theme: WallpaperTheme,
    apps: List<AppInfo>,
    useThemedIcons: Boolean,
    appInteractionActive: Boolean,
    drawerState: AnchoredDraggableState<DrawerValue>,
    onDismiss: () -> Unit,
    onPullDown: (Float) -> Float,
    onRelease: (Float) -> Unit,
    onAppLongPress: (AppInfo, Offset) -> Unit,
    onAppDragStart: (AppInfo, Offset) -> Unit,
    onAppDragMove: (Offset) -> Unit,
    onAppDragEnd: (Offset) -> Unit,
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    var query by remember { mutableStateOf("") }
    val gridState = rememberLazyGridState()

    // Same palette and motion as the context menu, so switching wallpapers
    // recolors the drawer instead of leaving it on generic Material surfaces.
    val colorSpec = MaterialTheme.motionScheme.defaultEffectsSpec<Color>()
    val drawerColor by animateColorAsState(
        targetValue = theme.containerColor,
        animationSpec = colorSpec,
        label = "drawerColor",
    )
    val fieldColor by animateColorAsState(
        targetValue = theme.rowColor,
        animationSpec = colorSpec,
        label = "drawerFieldColor",
    )
    val inkColor by animateColorAsState(
        targetValue = theme.inkColor,
        animationSpec = colorSpec,
        label = "drawerInkColor",
    )
    val accentColor by animateColorAsState(
        targetValue = theme.accentColor,
        animationSpec = colorSpec,
        label = "drawerAccentColor",
    )
    val themedIconBackground = theme.rowColor.toArgb()
    val themedIconForeground = theme.accentColor.toArgb()

    val visibleApps = remember(query, apps) {
        val filter = query.trim()
        if (filter.isEmpty()) {
            apps
        } else {
            apps.filter { it.label.contains(filter, ignoreCase = true) }
        }
    }

    val statusBarGap = with(density) {
        WindowInsets.statusBars.getTop(density).toDp()
    } + 12.dp
    val navBarGap = with(density) {
        WindowInsets.navigationBars.getBottom(density).toDp()
    }

    Surface(
        modifier = Modifier
            .fillMaxSize()
            .padding(top = statusBarGap),
        color = drawerColor,
        tonalElevation = 0.dp,
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .clickable(onClick = onDismiss, onClickLabel = "Close app drawer")
                    .pointerInput(onPullDown, onRelease, appInteractionActive) {
                        if (appInteractionActive) return@pointerInput
                        var netDragPx = 0f
                        detectDragGestures(
                            onDragStart = { netDragPx = 0f },
                            onDrag = { change, dragAmount ->
                                if (abs(dragAmount.y) > abs(dragAmount.x)) {
                                    change.consume()
                                    netDragPx += onPullDown(dragAmount.y)
                                }
                            },
                            onDragEnd = { onRelease(netDragPx) },
                            onDragCancel = { onRelease(netDragPx) },
                        )
                    },
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .size(width = 36.dp, height = 4.dp)
                        .clip(CircleShape)
                        .background(inkColor.copy(alpha = 0.38f)),
                )
            }

            TextField(
                value = query,
                onValueChange = { query = it },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Filled.Search,
                        contentDescription = null,
                    )
                },
                placeholder = { Text(text = "Search apps") },
                trailingIcon = if (query.isEmpty()) {
                    null
                } else {
                    {
                        IconButton(onClick = { query = "" }) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = "Clear search",
                            )
                        }
                    }
                },
                singleLine = true,
                shape = MaterialTheme.shapes.extraLarge,
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = fieldColor,
                    unfocusedContainerColor = fieldColor,
                    disabledContainerColor = fieldColor,
                    focusedTextColor = inkColor,
                    unfocusedTextColor = inkColor,
                    disabledTextColor = inkColor.copy(alpha = 0.5f),
                    cursorColor = accentColor,
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent,
                    disabledIndicatorColor = Color.Transparent,
                    focusedLeadingIconColor = accentColor,
                    unfocusedLeadingIconColor = accentColor,
                    disabledLeadingIconColor = accentColor.copy(alpha = 0.5f),
                    focusedTrailingIconColor = accentColor,
                    unfocusedTrailingIconColor = accentColor,
                    disabledTrailingIconColor = accentColor.copy(alpha = 0.5f),
                    focusedPlaceholderColor = inkColor.copy(alpha = 0.62f),
                    unfocusedPlaceholderColor = inkColor.copy(alpha = 0.62f),
                    disabledPlaceholderColor = inkColor.copy(alpha = 0.4f),
                ),
            )

            Spacer(Modifier.height(12.dp))

            if (visibleApps.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "No apps found",
                        style = MaterialTheme.typography.bodyMedium,
                        color = inkColor.copy(alpha = 0.68f),
                    )
                }
            } else {
                LazyVerticalGrid(
                    state = gridState,
                    columns = GridCells.Fixed(4),
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 8.dp)
                        .pointerInput(onPullDown, onRelease, gridState, drawerState, appInteractionActive) {
                            if (appInteractionActive) return@pointerInput
                            awaitPointerEventScope {
                                while (true) {
                                    val down = awaitFirstDown(requireUnconsumed = false)
                                    val atTop = gridState.firstVisibleItemIndex == 0 &&
                                        gridState.firstVisibleItemScrollOffset == 0
                                    val displaced = !drawerState.offset.isNaN() &&
                                        drawerState.offset > 0.5f
                                    var handling = atTop || displaced
                                    var netDragPx = 0f
                                    var released = false

                                    while (!released) {
                                        // Initial pass runs before the grid's own scroller,
                                        // so consuming here updates the drawer in the same frame.
                                        val event = awaitPointerEvent(PointerEventPass.Initial)
                                        val change = event.changes.firstOrNull {
                                            it.id == down.id
                                        }
                                        if (change == null) break

                                        val dy = change.positionChangeIgnoreConsumed().y
                                        if (handling &&
                                            ((atTop && dy > 0f) || (displaced && dy < 0f))
                                        ) {
                                            change.consume()
                                            netDragPx += onPullDown(dy)
                                        } else if (dy != 0f) {
                                            handling = false
                                        }

                                        if (change.changedToUp()) {
                                            released = true
                                        }
                                    }
                                    onRelease(netDragPx)
                                }
                            }
                        },
                    contentPadding = PaddingValues(bottom = 24.dp + navBarGap),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    items(items = visibleApps, key = { it.packageName }) { app ->
                        val icon = remember(
                            app.icon,
                            useThemedIcons,
                            themedIconBackground,
                            themedIconForeground,
                        ) {
                            if (useThemedIcons) {
                                app.icon.asThemedIcon(
                                    backgroundArgb = themedIconBackground,
                                    foregroundArgb = themedIconForeground,
                                )
                            } else {
                                app.icon
                            }
                        }
                        AppTile(
                            app = app,
                            icon = icon,
                            textColor = inkColor,
                            onClick = { launchApp(context, app.packageName) },
                            onLongPress = onAppLongPress,
                            onDragStart = onAppDragStart,
                            onDragMove = onAppDragMove,
                            onDragEnd = onAppDragEnd,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AppTile(
    app: AppInfo,
    icon: Drawable,
    textColor: Color,
    onClick: () -> Unit,
    onLongPress: (AppInfo, Offset) -> Unit,
    onDragStart: (AppInfo, Offset) -> Unit,
    onDragMove: (Offset) -> Unit,
    onDragEnd: (Offset) -> Unit,
) {
    val image = remember(icon) { icon.toImageBitmap() }
    val haptics = LocalHapticFeedback.current
    val density = LocalDensity.current
    val touchSlop = with(density) { 8.dp.toPx() }
    var coordinates by remember { mutableStateOf<LayoutCoordinates?>(null) }

    // Keep the gesture handler alive while the menu/drag state changes; only the
    // callbacks need to be fresh.
    val currentOnClick by rememberUpdatedState(onClick)
    val currentOnLongPress by rememberUpdatedState(onLongPress)
    val currentOnDragStart by rememberUpdatedState(onDragStart)
    val currentOnDragMove by rememberUpdatedState(onDragMove)
    val currentOnDragEnd by rememberUpdatedState(onDragEnd)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .onGloballyPositioned { coordinates = it }
            .pointerInput(app.packageName) {
                awaitPointerEventScope {
                    while (true) {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val start = down.position
                        val pointerId: PointerId = down.id
                        var lastWindowPosition = coordinates?.localToWindow(start) ?: start

                        // 1) Quick tap launches; movement before the menu is a grid scroll.
                        val menuTimedOut = withTimeoutOrNull(300L) {
                            while (true) {
                                val change = awaitPointerEvent(PointerEventPass.Main)
                                    .changes.firstOrNull { it.id == pointerId }
                                    ?: return@withTimeoutOrNull
                                lastWindowPosition = coordinates
                                    ?.localToWindow(change.position)
                                    ?: change.position
                                if ((change.position - start).getDistance() > touchSlop) {
                                    return@withTimeoutOrNull
                                }
                                if (change.changedToUp()) {
                                    currentOnClick()
                                    return@withTimeoutOrNull
                                }
                            }
                        } == null
                        if (!menuTimedOut) continue

                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        currentOnLongPress(app, lastWindowPosition)

                        // 2) Keep holding to dismiss the menu and start dragging. Moving
                        // after the menu appears also starts the drag immediately.
                        var dragStarted = false
                        val dragTimedOut = withTimeoutOrNull(400L) {
                            while (true) {
                                val change = awaitPointerEvent(PointerEventPass.Main)
                                    .changes.firstOrNull { it.id == pointerId }
                                    ?: return@withTimeoutOrNull
                                val windowPosition = coordinates
                                    ?.localToWindow(change.position)
                                    ?: change.position
                                lastWindowPosition = windowPosition
                                if (change.changedToUp()) return@withTimeoutOrNull
                                if ((change.position - start).getDistance() > touchSlop) {
                                    dragStarted = true
                                    change.consume()
                                    currentOnDragStart(app, windowPosition)
                                    currentOnDragMove(windowPosition)
                                    return@withTimeoutOrNull
                                }
                            }
                        } == null

                        if (dragTimedOut) {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            currentOnDragStart(app, lastWindowPosition)
                        } else if (!dragStarted) {
                            continue
                        }

                        // 3) Drag preview follows the finger. The parent closes the
                        // drawer on drag start, so the home grid is already revealed.
                        while (true) {
                            val change = awaitPointerEvent(PointerEventPass.Main)
                                .changes.firstOrNull { it.id == pointerId }
                                ?: break
                            val windowPosition = coordinates
                                ?.localToWindow(change.position)
                                ?: change.position
                            lastWindowPosition = windowPosition
                            val isUp = change.changedToUp()
                            change.consume()
                            currentOnDragMove(windowPosition)
                            if (isUp) {
                                currentOnDragEnd(windowPosition)
                                break
                            }
                        }
                    }
                }
            },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Image(
            bitmap = image,
            contentDescription = null,
            modifier = Modifier.size(48.dp),
            contentScale = ContentScale.Fit,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = app.label,
            modifier = Modifier.fillMaxWidth(),
            style = MaterialTheme.typography.labelSmall,
            color = textColor,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

internal data class AppInfo(
    val label: String,
    val packageName: String,
    val icon: Drawable,
)

internal fun loadInstalledApps(context: Context): List<AppInfo> {
    val packageManager = context.packageManager
    val launcherIntent = Intent(Intent.ACTION_MAIN, null).addCategory(Intent.CATEGORY_LAUNCHER)

    return packageManager
        .queryIntentActivities(launcherIntent, 0)
        .asSequence()
        .map { info ->
            AppInfo(
                label = info.loadLabel(packageManager).toString(),
                packageName = info.activityInfo.packageName,
                icon = info.loadIcon(packageManager),
            )
        }
        .distinctBy { it.packageName }
        .sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.label })
        .toList()
}

internal fun launchApp(context: Context, packageName: String) {
    val intent = context.packageManager.getLaunchIntentForPackage(packageName) ?: return
    context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
}

internal fun openAppInfo(context: Context, packageName: String) {
    val intent = Intent(
        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
        Uri.parse("package:$packageName"),
    )
    context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
}

@Suppress("DEPRECATION")
internal fun uninstallApp(context: Context, packageName: String) {
    val intent = Intent(
        Intent.ACTION_UNINSTALL_PACKAGE,
        Uri.parse("package:$packageName"),
    )
    context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
}

internal fun Drawable.toImageBitmap(): ImageBitmap {
    val width = intrinsicWidth.coerceAtLeast(1)
    val height = intrinsicHeight.coerceAtLeast(1)
    val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    setBounds(0, 0, width, height)
    draw(canvas)
    return bitmap.asImageBitmap()
}
