package frqme.isa.m3l

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.Drawable
import android.net.Uri
import android.provider.Settings
import android.speech.RecognizerIntent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.AnchoredDraggableState
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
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
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect
import kotlin.math.abs

@Composable
internal fun AppDrawer(
    theme: WallpaperTheme,
    apps: List<AppInfo>,
    useThemedIcons: Boolean,
    appInteractionActive: Boolean,
    drawerState: AnchoredDraggableState<DrawerValue>,
    hazeState: HazeState,
    hazeActive: Boolean,
    onDismiss: () -> Unit,
    onPullDown: (Float) -> Float,
    onRelease: (Float) -> Unit,
    onAppLongPress: (AppInfo, Offset) -> Unit,
    onAppDragStart: (AppInfo, Offset) -> Unit,
    onAppDragMove: (Offset) -> Unit,
    onAppDragEnd: (Offset) -> Unit,
    searchFocusToken: Int = 0,
    fallbackMostUsed: List<String> = emptyList(),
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
        targetValue = theme.searchBarSurface(),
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
    // Themed icons stay monochrome: a neutral ink glyph, never the accent hue.
    val themedIconForeground = theme.inkColor.toArgb()

    val visibleApps = remember(query, apps) {
        val filter = query.trim()
        if (filter.isEmpty()) {
            apps
        } else {
            apps.filter { it.label.contains(filter, ignoreCase = true) }
        }
    }

    // Launches are tracked locally, so no usage-access permission is needed.
    // Refresh when the drawer opens to pick up launches made from home.
    var usage by remember { mutableStateOf(loadAppUsage(context)) }
    LaunchedEffect(drawerState.settledValue) {
        if (drawerState.settledValue == DrawerValue.Open) {
            usage = loadAppUsage(context)
        }
    }

    val appByPackage = remember(apps) { apps.associateBy { it.packageName } }
    val rankedApps = remember(usage, apps) {
        apps.mapNotNull { app -> usage[app.packageName]?.let { app to it } }
            .sortedWith(
                compareByDescending<Pair<AppInfo, AppUsage>> { it.second.launches }
                    .thenByDescending { it.second.lastUsed },
            )
            .map { it.first }
    }
    // Until there is enough launch history, fill the row with the user's home apps.
    val mostUsedApps = remember(rankedApps, fallbackMostUsed, appByPackage) {
        val picked = LinkedHashMap<String, AppInfo>()
        rankedApps.take(MOST_USED_COUNT).forEach { picked[it.packageName] = it }
        if (picked.size < MOST_USED_COUNT) {
            fallbackMostUsed.forEach { packageName ->
                if (picked.size < MOST_USED_COUNT) {
                    appByPackage[packageName]?.let { picked[it.packageName] = it }
                }
            }
        }
        picked.values.toList()
    }
    val mostUsedPackages = remember(mostUsedApps) {
        mostUsedApps.mapTo(HashSet()) { it.packageName }
    }
    val sectioned = query.isBlank()
    val gridApps = remember(visibleApps, mostUsedPackages, sectioned) {
        if (sectioned) {
            visibleApps.filterNot { it.packageName in mostUsedPackages }
        } else {
            visibleApps
        }
    }

    val statusBarGap = with(density) {
        WindowInsets.statusBars.getTop(density).toDp()
    } + 12.dp
    val navBarGap = with(density) {
        WindowInsets.navigationBars.getBottom(density).toDp()
    }

    val drawerShape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    val hazeStyle = remember(theme, drawerColor) {
        HazeStyle(
            backgroundColor = drawerColor.copy(alpha = 0.82f),
            tint = HazeTint(drawerColor.copy(alpha = 0.72f)),
            blurRadius = 14.dp,
            fallbackTint = HazeTint(drawerColor),
        )
    }

    Surface(
        modifier = Modifier
            .fillMaxSize()
            .padding(top = statusBarGap)
            .clip(drawerShape)
            .then(
                if (hazeActive) {
                    Modifier.hazeEffect(
                        state = hazeState,
                        style = hazeStyle,
                    )
                } else {
                    Modifier
                },
            ),
        shape = drawerShape,
        color = if (hazeActive) Color.Transparent else drawerColor,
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

            GoogleSearchBar(
                query = query,
                onQueryChange = { query = it },
                onVoiceSearch = { launchVoiceSearch(context) },
                onLens = { launchGoogleLens(context) },
                containerColor = fieldColor,
                contentColor = inkColor,
                accentColor = accentColor,
                focusToken = searchFocusToken,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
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
                    if (sectioned && mostUsedApps.isNotEmpty()) {
                        item(key = "most-used", span = { GridItemSpan(maxLineSpan) }) {
                            MostUsedSection(
                                apps = mostUsedApps,
                                useThemedIcons = useThemedIcons,
                                themedIconBackground = themedIconBackground,
                                themedIconForeground = themedIconForeground,
                                inkColor = inkColor,
                                showDivider = gridApps.isNotEmpty(),
                                onAppLongPress = onAppLongPress,
                                onAppDragStart = onAppDragStart,
                                onAppDragMove = onAppDragMove,
                                onAppDragEnd = onAppDragEnd,
                                onLaunch = { app ->
                                    launchApp(context, app.packageName)
                                    usage = loadAppUsage(context)
                                },
                            )
                        }
                    }
                    items(items = gridApps, key = { it.packageName }) { app ->
                        val icon = rememberDrawerIcon(
                            app = app,
                            useThemedIcons = useThemedIcons,
                            backgroundArgb = themedIconBackground,
                            foregroundArgb = themedIconForeground,
                        )
                        AppTile(
                            app = app,
                            icon = icon,
                            textColor = inkColor,
                            onClick = {
                                launchApp(context, app.packageName)
                                usage = loadAppUsage(context)
                            },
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

private const val MOST_USED_COUNT = 4

@Composable
private fun rememberDrawerIcon(
    app: AppInfo,
    useThemedIcons: Boolean,
    backgroundArgb: Int,
    foregroundArgb: Int,
): Drawable = remember(app.icon, useThemedIcons, backgroundArgb, foregroundArgb) {
    if (useThemedIcons) {
        app.icon.asThemedIcon(
            backgroundArgb = backgroundArgb,
            foregroundArgb = foregroundArgb,
        )
    } else {
        app.icon
    }
}

/**
 * The four most launched apps, kept in the grid's four-column rhythm so the
 * section lines up with the full app list below the divider.
 */
@Composable
private fun MostUsedSection(
    apps: List<AppInfo>,
    useThemedIcons: Boolean,
    themedIconBackground: Int,
    themedIconForeground: Int,
    inkColor: Color,
    showDivider: Boolean,
    onLaunch: (AppInfo) -> Unit,
    onAppLongPress: (AppInfo, Offset) -> Unit,
    onAppDragStart: (AppInfo, Offset) -> Unit,
    onAppDragMove: (Offset) -> Unit,
    onAppDragEnd: (Offset) -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = "Most used",
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
            style = MaterialTheme.typography.labelMedium,
            color = inkColor.copy(alpha = 0.6f),
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            repeat(MOST_USED_COUNT) { index ->
                val app = apps.getOrNull(index)
                if (app == null) {
                    Spacer(Modifier.weight(1f))
                } else {
                    val icon = rememberDrawerIcon(
                        app = app,
                        useThemedIcons = useThemedIcons,
                        backgroundArgb = themedIconBackground,
                        foregroundArgb = themedIconForeground,
                    )
                    AppTile(
                        app = app,
                        icon = icon,
                        textColor = inkColor,
                        onClick = { onLaunch(app) },
                        onLongPress = onAppLongPress,
                        onDragStart = onAppDragStart,
                        onDragMove = onAppDragMove,
                        onDragEnd = onAppDragEnd,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
        if (showDivider) {
            HorizontalDivider(
                modifier = Modifier.padding(top = 14.dp),
                thickness = 1.dp,
                color = inkColor.copy(alpha = 0.14f),
            )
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
    modifier: Modifier = Modifier,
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
        modifier = modifier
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
            fontFamily = LocalHomeFont.current,
            color = textColor,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * The launcher's bottom-of-home search pill. It mirrors the drawer field but is a
 * trigger rather than an editor: tapping it opens the drawer with the search focused.
 */
@Composable
internal fun HomeSearchPill(
    theme: WallpaperTheme,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tappable: Boolean = true,
    pillHeight: Dp = 56.dp,
) {
    val context = LocalContext.current
    GoogleSearchBar(
        query = "",
        onQueryChange = {},
        onVoiceSearch = { launchVoiceSearch(context) },
        onLens = { launchGoogleLens(context) },
        // Plain theme surface: white on light, the dark surface on dark.
        containerColor = theme.searchBarSurface(),
        contentColor = theme.inkColor,
        accentColor = theme.accentColor,
        modifier = modifier,
        readOnly = true,
        onClick = onClick,
        tappable = tappable,
        height = pillHeight,
    )
}

/**
 * Material 3 search pill with a Google accent: the multicolor Google G leads a
 * themed app filter, with mic and Lens actions on the trailing side.
 */
@Composable
private fun GoogleSearchBar(
    query: String,
    onQueryChange: (String) -> Unit,
    onVoiceSearch: () -> Unit,
    onLens: () -> Unit,
    containerColor: Color,
    contentColor: Color,
    accentColor: Color,
    modifier: Modifier = Modifier,
    readOnly: Boolean = false,
    onClick: (() -> Unit)? = null,
    focusToken: Int = 0,
    tappable: Boolean = true,
    height: Dp = 56.dp,
) {
    val focusRequester = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    val iconColor = contentColor.copy(alpha = 0.7f)
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (pressed && onClick != null) 0.96f else 1f,
        animationSpec = spring(dampingRatio = 0.32f, stiffness = Spring.StiffnessMedium),
        label = "searchPillPress",
    )

    LaunchedEffect(focusToken) {
        if (focusToken > 0) focusRequester.requestFocus()
    }

    Surface(
        modifier = modifier
            .height(height)
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            }
            .then(
                if (tappable) {
                    Modifier.clickable(
                        interactionSource = interaction,
                        indication = null,
                        onClickLabel = "Search apps",
                    ) {
                        if (onClick != null) onClick() else focusRequester.requestFocus()
                    }
                } else {
                    Modifier
                },
            ),
        shape = CircleShape,
        color = containerColor,
        border = BorderStroke(1.dp, contentColor.copy(alpha = 0.08f)),
        tonalElevation = 0.dp,
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(start = 16.dp, end = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Image(
                painter = painterResource(R.drawable.ic_google_g),
                contentDescription = null,
                modifier = Modifier.size(20.dp),
            )
            Spacer(Modifier.width(10.dp))
            if (readOnly) {
                Text(
                    text = "Search apps",
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.bodyLarge,
                    color = contentColor.copy(alpha = 0.5f),
                    maxLines = 1,
                )
            } else {
                BasicTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    modifier = Modifier
                        .weight(1f)
                        .focusRequester(focusRequester),
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyLarge.copy(
                        color = contentColor,
                    ),
                    cursorBrush = SolidColor(accentColor),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(
                        onSearch = { focusManager.clearFocus() },
                    ),
                    decorationBox = { innerTextField ->
                        Box(
                            modifier = Modifier.fillMaxWidth(),
                            contentAlignment = Alignment.CenterStart,
                        ) {
                            if (query.isEmpty()) {
                                Text(
                                    text = "Search apps",
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = contentColor.copy(alpha = 0.5f),
                                    maxLines = 1,
                                )
                            }
                            innerTextField()
                        }
                    },
                )
            }
            if (!readOnly && query.isNotEmpty()) {
                IconButton(
                    onClick = { onQueryChange("") },
                    modifier = Modifier.size(40.dp),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = "Clear search",
                        tint = iconColor,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
            IconButton(
                onClick = onVoiceSearch,
                modifier = Modifier.size(40.dp),
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_google_mic),
                    contentDescription = "Voice search",
                    tint = iconColor,
                    modifier = Modifier.size(20.dp),
                )
            }
            IconButton(
                onClick = onLens,
                modifier = Modifier.size(40.dp),
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_google_lens),
                    contentDescription = "Search with Google Lens",
                    tint = iconColor,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}

@Suppress("DEPRECATION")
internal fun launchVoiceSearch(context: Context) {
    val intent = Intent(RecognizerIntent.ACTION_WEB_SEARCH)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    runCatching { context.startActivity(intent) }
        .onFailure { launchWebSearch(context) }
}

internal fun launchGoogleLens(context: Context) {
    val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://lens.google.com/"))
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    runCatching { context.startActivity(intent) }
}

private fun launchWebSearch(context: Context) {
    val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com/"))
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    runCatching { context.startActivity(intent) }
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
        .filterNot { it.packageName == context.packageName }
        .sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.label })
        .toList()
}

internal fun launchApp(context: Context, packageName: String) {
    val intent = context.packageManager.getLaunchIntentForPackage(packageName) ?: return
    recordAppLaunch(context, packageName)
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
