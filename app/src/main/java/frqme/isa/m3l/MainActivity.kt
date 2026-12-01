package frqme.isa.m3l

import android.Manifest
import android.app.Activity
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.AnchoredDraggableDefaults
import androidx.compose.foundation.gestures.AnchoredDraggableState
import androidx.compose.foundation.gestures.DraggableAnchors
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.anchoredDraggable
import androidx.compose.foundation.gestures.animateTo
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.isSystemInDarkTheme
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Widgets
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.changedToUp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import frqme.isa.m3l.ui.theme.AppTheme
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        enableEdgeToEdge()
        window.isNavigationBarContrastEnforced = false
        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = false
            isAppearanceLightNavigationBars = false
        }

        setContent {
            val context = LocalContext.current
            var themeMode by remember { mutableStateOf(loadThemeMode(context)) }
            AppTheme(darkTheme = themeMode.isDark(isSystemInDarkTheme())) {
                M3LScreen(
                    themeMode = themeMode,
                    onThemeModeChange = { mode ->
                        themeMode = mode
                        saveThemeMode(context, mode)
                    },
                )
            }
        }
    }
}

internal enum class DrawerValue { Closed, Open }

@Composable
internal fun M3LScreen(
    themeMode: HomeThemeMode,
    onThemeModeChange: (HomeThemeMode) -> Unit,
) {
    val context = LocalContext.current
    val homeRole = rememberHomeRoleUiState()
    var menuOpen by remember { mutableStateOf(false) }
    var settingsOpen by remember { mutableStateOf(false) }
    var useThemedIcons by remember { mutableStateOf(loadThemedIcons(context)) }
    val drawerState = remember { AnchoredDraggableState(DrawerValue.Closed) }
    var searchFocusToken by remember { mutableIntStateOf(0) }
    var wallpapers by remember { mutableStateOf(loadWallpapers(context)) }
    var selectedWallpaperId by remember {
        mutableStateOf(loadSelectedWallpaper(context, wallpapers).id)
    }
    var wallpaperSlots by remember { mutableStateOf(loadWallpaperSlots(context, wallpapers)) }
    var wallpaperManagerOpen by remember { mutableStateOf(false) }
    var iconShape by remember { mutableStateOf(loadIconShape(context)) }
    var homeAccent by remember { mutableStateOf(loadHomeAccent(context)) }
    var homeFont by remember { mutableStateOf(loadHomeFont(context)) }
    var dockBackground by remember { mutableStateOf(loadDockBackground(context)) }
    var touchOffset by remember { mutableStateOf(Offset.Zero) }
    var cardSize by remember { mutableStateOf(IntSize.Zero) }

    val apps = remember { loadInstalledApps(context) }
    val hazeState = rememberHazeState()
    var homeItems by remember { mutableStateOf(loadHomeItems(context)) }
    val pagerState = rememberPagerState(pageCount = { HOME_PAGE_COUNT })
    var dockItems by remember { mutableStateOf(loadDockItems(context)) }
    var homeWidget by remember { mutableStateOf(loadHomeWidgetStyle(context)) }
    var widgetPickerOpen by remember { mutableStateOf(false) }
    var enabledWidgets by remember { mutableStateOf(loadHomeWidgets(context)) }
    var systemWidgets by remember { mutableStateOf(loadSystemWidgets(context)) }

    var permissionTick by remember { mutableIntStateOf(0) }
    val locationGranted = remember(permissionTick) {
        hasPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) ||
            hasPermission(context, Manifest.permission.ACCESS_FINE_LOCATION)
    }
    val calendarGranted = remember(permissionTick) {
        hasPermission(context, Manifest.permission.READ_CALENDAR)
    }
    val needsWeather = HomeWidgetId.Weather in enabledWidgets ||
        HomeWidgetId.Glance in enabledWidgets
    val needsCalendar = HomeWidgetId.Glance in enabledWidgets

    val widgetPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { permissionTick++ }

    LaunchedEffect(needsWeather, needsCalendar, permissionTick) {
        val missingLocation = needsWeather && !locationGranted
        val missingCalendar = needsCalendar && !calendarGranted
        if (missingLocation || missingCalendar) {
            val prefs = context.getSharedPreferences(PREFS_WIDGETS, Context.MODE_PRIVATE)
            if (!prefs.getBoolean("widget_permissions_asked", false)) {
                prefs.edit().putBoolean("widget_permissions_asked", true).apply()
                val permissions = buildList {
                    if (missingLocation) add(Manifest.permission.ACCESS_COARSE_LOCATION)
                    if (missingCalendar) add(Manifest.permission.READ_CALENDAR)
                }
                widgetPermissionLauncher.launch(permissions.toTypedArray())
            }
        }
    }

    val widgetWeather = rememberWeather(context, needsWeather, locationGranted)
    val widgetAgenda = rememberAgenda(context, needsCalendar, calendarGranted)
    val widgetBattery = rememberBattery(context)
    val audioBands = rememberAudioBands(HomeWidgetId.Visualizer in enabledWidgets)
    val widgetNowPlaying = rememberNowPlaying(HomeWidgetId.Glance in enabledWidgets)
    LaunchedEffect(apps) {
        if (!isDockInitialized(context)) {
            dockItems = defaultDockItems(apps)
            saveDockItems(context, dockItems)
            markDockInitialized(context)
        }
    }
    // Seeds the drawer's most-used row before enough launches are recorded.
    val homeAppOrder = remember(homeItems) {
        homeItems.flatMap { item ->
            when (item) {
                is HomeItem.App -> listOf(item.packageName)
                is HomeItem.Folder -> item.packageNames
                HomeItem.Empty -> emptyList()
            }
        }.distinct()
    }
    var homeGridBounds by remember { mutableStateOf(Rect.Zero) }
    var removeTargetBounds by remember { mutableStateOf(Rect.Zero) }

    var openFolderSlot by remember { mutableIntStateOf(-1) }
    var folderOpen by remember { mutableStateOf(false) }
    var folderIconRect by remember { mutableStateOf(Rect.Zero) }
    val folderTransition = remember { MutableTransitionState(false) }

    var appMenu by remember { mutableStateOf<AppInfo?>(null) }
    var appMenuTouch by remember { mutableStateOf(Offset.Zero) }
    var appMenuSize by remember { mutableStateOf(IntSize.Zero) }

    var dragItem by remember { mutableStateOf<DragItem?>(null) }
    var dragPosition by remember { mutableStateOf(Offset.Zero) }

    val selectedWallpaper = wallpapers.firstOrNull { it.id == selectedWallpaperId }
        ?: wallpapers.first()
    val darkTheme = themeMode.isDark(isSystemInDarkTheme())
    val selectedTheme = selectedWallpaper.theme
        .withAccent(homeAccent)
        .withAppearance(darkTheme)
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val hapticFeedback = LocalHapticFeedback.current
    val density = LocalDensity.current
    val gestureThresholdPx = with(density) { 56.dp.toPx() }

    fun promptForAccessibility() {
        if (isAccessibilityServiceEnabled(context)) {
            // Enabled but not connected yet (e.g. just turned on): a retry later works.
            scope.launch {
                snackbarHostState.showSnackbar(
                    "M3L gestures are still starting up. Try again in a moment.",
                )
            }
            return
        }
        scope.launch {
            val result = snackbarHostState.showSnackbar(
                message = "Turn on M3L accessibility for double-tap and swipe gestures.",
                actionLabel = "Settings",
                duration = SnackbarDuration.Long,
            )
            if (result == SnackbarResult.ActionPerformed) {
                openAccessibilitySettings(context)
            }
        }
    }

    // --- System (Android app) widgets -------------------------------------
    fun persistSystemWidgets(next: List<SystemWidgetPlacement>) {
        systemWidgets = next
        saveSystemWidgets(context, next)
    }

    fun addSystemWidget(appWidgetId: Int, info: AppWidgetProviderInfo) {
        val (width, height) = defaultSystemWidgetSize(info)
        val placement = SystemWidgetPlacement(
            appWidgetId = appWidgetId,
            provider = info.provider.flattenToString(),
            fractionX = 0.5f,
            fractionY = (0.28f + (systemWidgets.size % 3) * 0.14f).coerceIn(0.2f, 0.8f),
            widthDp = width,
            heightDp = height,
        )
        persistSystemWidgets(systemWidgets + placement)
    }

    fun removeSystemWidget(placement: SystemWidgetPlacement) {
        SystemWidgetHost.get(context).deleteAppWidgetId(placement.appWidgetId)
        persistSystemWidgets(
            systemWidgets.filterNot { it.appWidgetId == placement.appWidgetId },
        )
    }

    var pendingSystemWidget by remember {
        mutableStateOf<Pair<Int, AppWidgetProviderInfo>?>(null)
    }
    val systemWidgetBindLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        val pending = pendingSystemWidget ?: return@rememberLauncherForActivityResult
        pendingSystemWidget = null
        val (appWidgetId, info) = pending
        val manager = AppWidgetManager.getInstance(context)
        val bound = result.resultCode == Activity.RESULT_OK &&
            manager.bindAppWidgetIdIfAllowed(appWidgetId, info.provider)
        if (bound) {
            addSystemWidget(appWidgetId, info)
        } else {
            SystemWidgetHost.get(context).deleteAppWidgetId(appWidgetId)
            scope.launch {
                snackbarHostState.showSnackbar(
                    "Couldn't add that widget. Set M3L as your home app, then try again.",
                )
            }
        }
    }

    val effectsSpec = MaterialTheme.motionScheme.defaultEffectsSpec<Float>()
    val drawerSnapSpec = spring<Float>(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = Spring.StiffnessMedium,
        visibilityThreshold = 0.001f,
    )
    val drawerFlingBehavior = AnchoredDraggableDefaults.flingBehavior(
        state = drawerState,
        positionalThreshold = { gestureThresholdPx },
        animationSpec = drawerSnapSpec,
    )

    val scrimAlpha by animateFloatAsState(
        targetValue = if (menuOpen) 0.18f else 0f,
        animationSpec = effectsSpec,
        label = "scrimAlpha",
    )

    fun closeDrawer() {
        scope.launch { drawerState.animateTo(DrawerValue.Closed, drawerSnapSpec) }
    }

    fun openSearch() {
        if (menuOpen) menuOpen = false
        if (drawerState.settledValue == DrawerValue.Open) {
            searchFocusToken++
        } else {
            scope.launch {
                drawerState.animateTo(DrawerValue.Open, drawerSnapSpec)
                searchFocusToken++
            }
        }
    }

    // A short pull is enough: commit closed once the net drag passes 56.dp, otherwise
    // return to the open anchor. No nearest-anchor settle, so no huge swipe is needed.
    fun settleDrawer(netDragPx: Float) {
        if (abs(netDragPx) < 0.5f) return
        val target = if (netDragPx > gestureThresholdPx) {
            DrawerValue.Closed
        } else {
            DrawerValue.Open
        }
        scope.launch { drawerState.animateTo(target, drawerSnapSpec) }
    }

    fun homeSlotAt(position: Offset, page: Int = pagerState.currentPage): Int? {
        val bounds = homeGridBounds
        if (bounds.isEmpty) return null
        // Expand bounds slightly to be more forgiving for drops near edges (~24dp)
        val pad = 72f // ~24dp at 3x density
        val expanded = android.graphics.Rect(
            (bounds.left - pad).toInt(),
            (bounds.top - pad).toInt(),
            (bounds.right + pad).toInt(),
            (bounds.bottom + pad).toInt(),
        )
        if (position.x < expanded.left || position.x > expanded.right) return null
        if (position.y < expanded.top || position.y > expanded.bottom) return null
        val cellWidth = expanded.width() / HOME_PAGE_COLUMNS.toFloat()
        val cellHeight = expanded.height() / HOME_PAGE_ROWS.toFloat()
        if (cellWidth <= 0f || cellHeight <= 0f) return null
        val col = ((position.x - expanded.left) / cellWidth).toInt()
            .coerceIn(0, HOME_PAGE_COLUMNS - 1)
        val row = ((position.y - expanded.top) / cellHeight).toInt()
            .coerceIn(0, HOME_PAGE_ROWS - 1)
        return page * HOME_PAGE_SLOTS + row * HOME_PAGE_COLUMNS + col
    }

    fun updateHome(next: List<HomeItem>) {
        homeItems = next
        saveHomeItems(context, next)
    }

    fun closeFolder() {
        folderOpen = false
        folderTransition.targetState = false
    }

    fun openFolder(slot: Int, bounds: Rect) {
        openFolderSlot = slot
        folderIconRect = bounds
        folderOpen = true
        folderTransition.targetState = true
    }

    fun renameFolder(slot: Int, name: String) {
        val next = homeItems.toMutableList()
        val folder = next.getOrNull(slot) as? HomeItem.Folder ?: return
        next[slot] = folder.copy(name = name.ifBlank { DEFAULT_FOLDER_NAME })
        updateHome(next)
    }

    fun removeFromFolder(items: MutableList<HomeItem>, slot: Int, packageName: String) {
        val folder = items.getOrNull(slot) as? HomeItem.Folder ?: return
        val remaining = folder.packageNames.filterNot { it == packageName }
        items[slot] = when (remaining.size) {
            0 -> HomeItem.Empty
            1 -> HomeItem.App(remaining.first())
            else -> folder.copy(packageNames = remaining)
        }
    }

    fun removeFromHome(drag: DragItem) {
        val next = homeItems.toMutableList()
        when (drag.source) {
            DragSource.Home -> if (next.getOrNull(drag.sourceSlot) is HomeItem.App) {
                next[drag.sourceSlot] = HomeItem.Empty
            }
            DragSource.Folder -> removeFromFolder(next, drag.sourceSlot, drag.app.packageName)
            DragSource.Drawer -> return
        }
        updateHome(next)
        scope.launch { snackbarHostState.showSnackbar("${drag.app.label} removed") }
    }

    fun placeAppOnHome(app: AppInfo, index: Int): Boolean {
        if (index !in 0 until HOME_SLOTS) return false
        val next = homeItems.toMutableList()
        when (val target = next.getOrNull(index)) {
            is HomeItem.Folder -> next[index] = target.adding(app.packageName)
            is HomeItem.App -> next[index] = HomeItem.Folder(
                name = DEFAULT_FOLDER_NAME,
                packageNames = listOf(target.packageName, app.packageName),
            )
            else -> next[index] = HomeItem.App(app.packageName)
        }
        updateHome(next)
        return true
    }

    // Returns a snackbar message when the drop changed anything worth noting.
    fun dropOnHome(drag: DragItem, target: Int): String? {
        if (target !in 0 until HOME_SLOTS) return null
        // Dropping back onto the slot it came from is a no-op.
        if (drag.source != DragSource.Drawer && drag.sourceSlot == target) return null

        val next = homeItems.toMutableList()
        when (drag.source) {
            DragSource.Home -> if (next.getOrNull(drag.sourceSlot) is HomeItem.App) {
                next[drag.sourceSlot] = HomeItem.Empty
            }
            DragSource.Folder -> removeFromFolder(next, drag.sourceSlot, drag.app.packageName)
            DragSource.Drawer -> Unit
        }

        val targetItem = next.getOrNull(target) ?: return null
        var message: String? = null
        when (targetItem) {
            HomeItem.Empty -> next[target] = HomeItem.App(drag.app.packageName)
            is HomeItem.App -> {
                if (targetItem.packageName == drag.app.packageName) {
                    // Same app already there; from home it is just a move.
                    if (drag.source == DragSource.Home) return null
                } else {
                    next[target] = HomeItem.Folder(
                        name = DEFAULT_FOLDER_NAME,
                        packageNames = listOf(
                            targetItem.packageName,
                            drag.app.packageName,
                        ),
                    )
                    message = "Folder created"
                }
            }
            is HomeItem.Folder -> {
                if (drag.app.packageName !in targetItem.packageNames) {
                    next[target] = targetItem.adding(drag.app.packageName)
                    message = "${drag.app.label} added to ${targetItem.name}"
                }
            }
        }
        if (message == null && drag.source == DragSource.Drawer) {
            message = "${drag.app.label} added to home"
        }
        updateHome(next)
        return message
    }

    fun addAppToFirstFreeSlot(app: AppInfo) {
        val index = homeItems.indexOfFirst { it is HomeItem.Empty }
        if (index < 0) {
            scope.launch { snackbarHostState.showSnackbar("Home grid is full") }
            return
        }
        if (placeAppOnHome(app, index)) {
            scope.launch { snackbarHostState.showSnackbar("${app.label} added to home") }
            closeDrawer()
        }
    }

    fun handleAppLongPress(app: AppInfo, position: Offset) {
        appMenu = app
        appMenuTouch = position
        appMenuSize = IntSize.Zero
    }

    fun startAppDrag(app: AppInfo, source: DragSource, sourceSlot: Int, position: Offset) {
        appMenu = null
        dragItem = DragItem(
            app = app,
            source = source,
            sourceSlot = sourceSlot,
            origin = position,
        )
        dragPosition = position
        // The drawer gets out of the way so the home grid is a drop target. A
        // folder stays composed while an icon is dragged out of it, so the
        // gesture keeps receiving events; it just fades out of sight.
        if (source == DragSource.Drawer) closeDrawer()
    }

    fun handleAppDragMove(position: Offset) {
        dragPosition = position
    }

    fun handleAppDragEnd(position: Offset) {
        val drag = dragItem
        dragItem = null
        dragPosition = Offset.Zero
        closeDrawer()

        if (drag == null) return
        // Dropping on the remove target deletes the icon from the home layout.
        val removePadding = with(density) { 20.dp.toPx() }
        if (drag.source != DragSource.Drawer &&
            removeTargetBounds.inflate(removePadding).contains(position)
        ) {
            removeFromHome(drag)
            if (drag.source == DragSource.Folder) closeFolder()
            return
        }
        // A folder icon only leaves its folder once the drag actually travels;
        // releasing in place just closes the folder again.
        val moved = (position - drag.origin).getDistance()
        val traveledEnough = drag.source != DragSource.Folder ||
            moved > with(density) { 48.dp.toPx() }
        val slot = if (traveledEnough) homeSlotAt(position) else null
        val message = if (slot != null) dropOnHome(drag, slot) else null
        // Releasing an icon back over its own folder keeps the folder open.
        val returnedToFolder = drag.source == DragSource.Folder &&
            (!traveledEnough || slot == null || slot == drag.sourceSlot)
        if (drag.source == DragSource.Folder && !returnedToFolder) closeFolder()
        if (message != null) {
            scope.launch { snackbarHostState.showSnackbar(message) }
        }
    }

    val dragActive = dragItem != null
    val hoverIndex = if (dragActive) homeSlotAt(dragPosition) ?: -1 else -1
    val homeDragSourceSlot = if (dragItem?.source != DragSource.Drawer) {
        dragItem?.sourceSlot ?: -1
    } else {
        -1
    }

    BackHandler(enabled = drawerState.settledValue == DrawerValue.Open &&
        appMenu == null && dragItem == null) { closeDrawer() }
    BackHandler(enabled = menuOpen) { menuOpen = false }
    BackHandler(enabled = appMenu != null) { appMenu = null }
    BackHandler(enabled = folderOpen) { closeFolder() }
    BackHandler(enabled = dragItem != null) {
        dragItem = null
        closeDrawer()
    }

    fun setThemedIcons(enabled: Boolean) {
        useThemedIcons = enabled
        saveThemedIcons(context, enabled)
    }

    fun applyWallpaper(wallpaper: HomeWallpaper) {
        selectedWallpaperId = wallpaper.id
        saveSelectedWallpaper(context, wallpaper.id)
    }

    fun setWallpaperSlots(next: List<String>) {
        val trimmed = next.distinct().take(WallpaperSlotCount)
        wallpaperSlots = trimmed
        saveWallpaperSlots(context, trimmed)
    }

    fun toggleDock(app: AppInfo) {
        val next = dockItems.toMutableList()
        val current = next.indexOf(app.packageName)
        if (current >= 0) {
            next[current] = null
        } else {
            val freeSlot = next.indexOfFirst { it == null }
            if (freeSlot < 0) {
                scope.launch { snackbarHostState.showSnackbar("Dock is full") }
                return
            }
            next[freeSlot] = app.packageName
        }
        dockItems = next
        saveDockItems(context, next)
    }

    fun showStub(label: String) {
        scope.launch { snackbarHostState.showSnackbar("$label is coming soon") }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = Color.Transparent,
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { _ ->
        CompositionLocalProvider(
            LocalIconShape provides iconShape.shape,
            LocalHomeFont provides homeFont.family,
        ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .clipToBounds()
                .background(Color.Black),
        ) {
            val safeTopPx = WindowInsets.statusBars.getTop(density).toFloat()
            val safeBottomPx = WindowInsets.navigationBars.getBottom(density).toFloat()
            val padPx = with(density) { 16.dp.toPx() }

            // Use the expected size until onSizeChanged reports the real one so the
            // animation pivot never jumps mid-expansion.
            val expectedWidthPx = minOf(
                constraints.maxWidth * 0.78f,
                with(density) { 300.dp.toPx() },
            )
            val expectedHeightPx = with(density) { 320.dp.toPx() }
            val cardWidthPx = if (cardSize.width > 0) {
                cardSize.width.toFloat()
            } else {
                expectedWidthPx
            }
            val cardHeightPx = if (cardSize.height > 0) {
                cardSize.height.toFloat()
            } else {
                expectedHeightPx
            }

            val minX = padPx
            val maxX = (constraints.maxWidth - padPx - cardWidthPx).coerceAtLeast(minX)
            val minY = safeTopPx + padPx
            val maxY = (constraints.maxHeight - safeBottomPx - padPx - cardHeightPx)
                .coerceAtLeast(minY)

            // Top-right corner starts at the finger; clamping keeps the card on screen.
            val cardX = (touchOffset.x - cardWidthPx).coerceIn(minX, maxX)
            val cardY = touchOffset.y.coerceIn(minY, maxY)

            // Usually (1f, 0f); if edge-clamped, still bloom from the finger point.
            val popupOrigin = TransformOrigin(
                ((touchOffset.x - cardX) / cardWidthPx).coerceIn(0f, 1f),
                ((touchOffset.y - cardY) / cardHeightPx).coerceIn(0f, 1f),
            )

            val appCardWidthPx = if (appMenuSize.width > 0) {
                appMenuSize.width.toFloat()
            } else {
                with(density) { 208.dp.toPx() }
            }
            val appCardHeightPx = if (appMenuSize.height > 0) {
                appMenuSize.height.toFloat()
            } else {
                with(density) { 164.dp.toPx() }
            }
            val appMaxX = (constraints.maxWidth - padPx - appCardWidthPx).coerceAtLeast(minX)
            val appMaxY = (constraints.maxHeight - safeBottomPx - padPx - appCardHeightPx)
                .coerceAtLeast(minY)
            val appCardX = (appMenuTouch.x - appCardWidthPx).coerceIn(minX, appMaxX)
            val appCardY = appMenuTouch.y.coerceIn(minY, appMaxY)

            val popupSpring = spring<Float>(
                dampingRatio = 0.78f,
                stiffness = Spring.StiffnessMediumLow,
            )

            val drawerTravelPx = constraints.maxHeight.coerceAtLeast(1).toFloat()
            val drawerAnchors = remember(drawerTravelPx) {
                DraggableAnchors<DrawerValue> {
                    DrawerValue.Open at 0f
                    DrawerValue.Closed at drawerTravelPx
                }
            }
            SideEffect { drawerState.updateAnchors(drawerAnchors) }

            // Stop capturing the home screen for blur once the drawer is
            // effectively off-screen.
            val drawerHazeActive by remember(drawerTravelPx) {
                derivedStateOf {
                    val offset = drawerState.offset
                    offset.isNaN() || offset < drawerTravelPx * 0.92f
                }
            }

            // Home canvas: hold opens the menu; an upward drag pulls the drawer with the finger.
            androidx.compose.foundation.layout.Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(menuOpen, drawerState.settledValue, dragActive) {
                        if (!menuOpen &&
                            !dragActive &&
                            drawerState.settledValue == DrawerValue.Closed
                        ) {
                            detectTapGestures(
                                onDoubleTap = {
                                    hapticFeedback.performHapticFeedback(
                                        HapticFeedbackType.LongPress,
                                    )
                                    if (!M3LAccessibilityService.lockScreen()) {
                                        promptForAccessibility()
                                    }
                                },
                                onLongPress = { offset ->
                                    touchOffset = offset
                                    hapticFeedback.performHapticFeedback(
                                        HapticFeedbackType.LongPress,
                                    )
                                    menuOpen = true
                                },
                            )
                        }
                    }
                    .anchoredDraggable(
                        state = drawerState,
                        orientation = Orientation.Vertical,
                        enabled = !menuOpen &&
                            !dragActive &&
                            drawerState.settledValue == DrawerValue.Closed,
                        flingBehavior = drawerFlingBehavior,
                    )
                    .pointerInput(menuOpen, drawerState.settledValue, dragActive) {
                        if (menuOpen ||
                            dragActive ||
                            drawerState.settledValue != DrawerValue.Closed
                        ) {
                            return@pointerInput
                        }
                        // Swipe down on empty home space opens the notification shade.
                        val trigger = 72.dp.toPx()
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = true)
                            var totalX = 0f
                            var totalY = 0f
                            var fired = false
                            while (true) {
                                val event = awaitPointerEvent(PointerEventPass.Main)
                                val change = event.changes
                                    .firstOrNull { it.id == down.id } ?: break
                                if (!change.pressed) break
                                val delta = change.positionChange()
                                totalX += delta.x
                                totalY += delta.y
                                if (
                                    !fired &&
                                    totalY > trigger &&
                                    totalY > abs(totalX) * 1.4f
                                ) {
                                    fired = true
                                    change.consume()
                                    if (!M3LAccessibilityService.expandNotifications()) {
                                        promptForAccessibility()
                                    }
                                } else if (fired) {
                                    change.consume()
                                }
                            }
                        }
                    }
                    .hazeSource(state = hazeState),
            ) {
                WallpaperCanvas(selectedWallpaper, Modifier.fillMaxSize())
                HorizontalPager(
                    state = pagerState,
                    userScrollEnabled = !dragActive,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .windowInsetsPadding(WindowInsets.statusBars)
                        .padding(horizontal = 10.dp)
                        .padding(top = 288.dp)
                        .height((HOME_PAGE_ROWS * 88).dp),
                ) { page ->
                    HomeAppGrid(
                        items = homeItems.subList(
                            page * HOME_PAGE_SLOTS,
                            (page + 1) * HOME_PAGE_SLOTS,
                        ),
                        apps = apps,
                        theme = selectedTheme,
                        useThemedIcons = useThemedIcons,
                        dropActive = dragActive,
                        hoverIndex = hoverIndex,
                        dragSourceSlot = homeDragSourceSlot,
                        onAppClick = { packageName -> launchApp(context, packageName) },
                        onFolderClick = { _, slot, bounds -> openFolder(slot, bounds) },
                        onItemDragStart = { app, slot, position ->
                            startAppDrag(app, DragSource.Home, slot, position)
                        },
                        onItemDragMove = { position -> handleAppDragMove(position) },
                        onItemDragEnd = { position -> handleAppDragEnd(position) },
                        onBounds = { bounds ->
                            if (page == pagerState.currentPage) homeGridBounds = bounds
                        },
                        pageOffset = page * HOME_PAGE_SLOTS,
                    )
                }

                HomePageIndicator(
                    pageCount = HOME_PAGE_COUNT,
                    currentPage = pagerState.currentPage,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .windowInsetsPadding(WindowInsets.navigationBars)
                        .padding(bottom = 108.dp),
                )

                HomeDock(
                    items = dockItems,
                    apps = apps,
                    theme = selectedTheme,
                    useThemedIcons = useThemedIcons,
                    showBackground = dockBackground,
                    onAppClick = { packageName -> launchApp(context, packageName) },
                    onAppLongPress = { app, position -> handleAppLongPress(app, position) },
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .windowInsetsPadding(WindowInsets.navigationBars)
                        .padding(horizontal = 16.dp)
                        .padding(bottom = 24.dp),
                )

                SystemWidgetsLayer(
                    theme = selectedTheme,
                    widgets = systemWidgets,
                    onUpdate = { updated ->
                        persistSystemWidgets(
                            systemWidgets.map { placement ->
                                if (placement.appWidgetId == updated.appWidgetId) {
                                    updated
                                } else {
                                    placement
                                }
                            },
                        )
                    },
                    onRemove = { placement -> removeSystemWidget(placement) },
                    modifier = Modifier.fillMaxSize(),
                )

                FloatingHomeWidgets(
                    theme = selectedTheme,
                    weather = widgetWeather,
                    battery = widgetBattery,
                    audio = audioBands,
                    agenda = widgetAgenda,
                    nowPlaying = widgetNowPlaying,
                    onMediaToggle = { toggleNowPlaying(context) },
                    clockStyle = homeWidget,
                    showClockDate = HomeWidgetId.Glance !in enabledWidgets,
                    enabled = enabledWidgets,
                    onDisableWidget = { widget ->
                        enabledWidgets = enabledWidgets - widget
                        saveHomeWidgets(context, enabledWidgets)
                    },
                    onSearch = { openSearch() },
                    modifier = Modifier.fillMaxSize(),
                )

                if (homeRole.showPrompt) {
                    DefaultLauncherPrompt(
                        theme = selectedTheme,
                        onRequest = homeRole.requestDefault,
                        onDismiss = homeRole.dismissPrompt,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .windowInsetsPadding(WindowInsets.navigationBars)
                            .padding(horizontal = 20.dp)
                            .padding(bottom = 284.dp),
                    )
                }
            }

            // Barely-there scrim, interactive only while the menu is open.
            androidx.compose.foundation.layout.Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = scrimAlpha))
                    .then(
                        if (menuOpen) {
                            Modifier.clickable(
                                indication = null,
                                interactionSource = remember { MutableInteractionSource() },
                                onClickLabel = "Close customization menu",
                            ) { menuOpen = false }
                        } else {
                            Modifier
                        },
                    ),
            )

            // Touch-anchored context menu; it blooms from its top-right corner under the finger.
            AnimatedVisibility(
                visible = menuOpen,
                modifier = Modifier.offset {
                    IntOffset(cardX.roundToInt(), cardY.roundToInt())
                },
                enter = fadeIn(animationSpec = tween(120)) +
                    scaleIn(
                        animationSpec = popupSpring,
                        initialScale = 0.68f,
                        transformOrigin = popupOrigin,
                    ),
                exit = fadeOut(animationSpec = tween(120)) +
                    scaleOut(
                        animationSpec = popupSpring,
                        targetScale = 0.82f,
                        transformOrigin = popupOrigin,
                    ),
            ) {
                HomeContextMenu(
                    selectedTheme = selectedTheme,
                    wallpapers = wallpaperSlots.mapNotNull { id ->
                        wallpapers.firstOrNull { it.id == id }
                    },
                    selectedWallpaperId = selectedWallpaper.id,
                    onSelectWallpaper = { id ->
                        wallpapers.firstOrNull { it.id == id }?.let { applyWallpaper(it) }
                    },
                    onWallpaperManager = {
                        menuOpen = false
                        wallpaperManagerOpen = true
                    },
                    onStub = { label -> showStub(label) },
                    onWidgets = {
                        menuOpen = false
                        widgetPickerOpen = true
                    },
                    onSettings = {
                        menuOpen = false
                        settingsOpen = true
                    },
                    onSizeChanged = { cardSize = it },
                )
            }

            // The drawer is always in the layout and its offset comes from the anchored
            // draggable state, so gestures, release, and interruption all share one source.
            androidx.compose.foundation.layout.Box(
                modifier = Modifier
                    .fillMaxSize()
                    .offset {
                        val offset = drawerState.offset
                        IntOffset(
                            0,
                            (if (offset.isNaN()) drawerTravelPx else offset).roundToInt(),
                        )
                    },
            ) {
                AppDrawer(
                    theme = selectedTheme,
                    apps = apps,
                    useThemedIcons = useThemedIcons,
                    appInteractionActive = appMenu != null || dragItem != null,
                    drawerState = drawerState,
                    hazeState = hazeState,
                    hazeActive = drawerHazeActive,
                    onDismiss = { closeDrawer() },
                    onPullDown = { delta -> drawerState.dispatchRawDelta(delta) },
                    onRelease = { netDragPx -> settleDrawer(netDragPx) },
                    onAppLongPress = { app, position -> handleAppLongPress(app, position) },
                    onAppDragStart = { app, position ->
                        startAppDrag(app, DragSource.Drawer, -1, position)
                    },
                    onAppDragMove = { position -> handleAppDragMove(position) },
                    onAppDragEnd = { position -> handleAppDragEnd(position) },
                    searchFocusToken = searchFocusToken,
                    fallbackMostUsed = homeAppOrder,
                )
            }

            val openFolderItem = if (folderOpen || folderTransition.currentState) {
                homeItems.getOrNull(openFolderSlot) as? HomeItem.Folder
            } else {
                null
            }
            val folderOrigin = TransformOrigin(
                if (constraints.maxWidth > 0) {
                    (folderIconRect.center.x / constraints.maxWidth).coerceIn(0f, 1f)
                } else {
                    0.5f
                },
                if (constraints.maxHeight > 0) {
                    (folderIconRect.center.y / constraints.maxHeight).coerceIn(0f, 1f)
                } else {
                    0.5f
                },
            )
            val folderPanelWidth = with(density) {
                (if (homeGridBounds.width > 0f) homeGridBounds.width.toDp() else 360.dp)
                    .coerceIn(280.dp, 420.dp)
            }
            val folderScrimAlpha by animateFloatAsState(
                targetValue = if (folderOpen && dragItem?.source != DragSource.Folder) {
                    0.46f
                } else {
                    0f
                },
                animationSpec = tween(160),
                label = "folderScrim",
            )

            // Folder scrim. Kept in the layout so it can fade out with the panel;
            // only interactive while the folder is actually open.
            androidx.compose.foundation.layout.Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = folderScrimAlpha))
                    .then(
                        if (folderOpen) {
                            Modifier.clickable(
                                indication = null,
                                interactionSource = remember { MutableInteractionSource() },
                                onClickLabel = "Close folder",
                            ) { closeFolder() }
                        } else {
                            Modifier
                        },
                    ),
            )

            // The folder panel scales out of the folder icon, like Launcher3's folder.
            AnimatedVisibility(
                visibleState = folderTransition,
                modifier = Modifier.fillMaxSize(),
                enter = fadeIn(animationSpec = tween(120)) +
                    scaleIn(
                        animationSpec = popupSpring,
                        initialScale = 0.22f,
                        transformOrigin = folderOrigin,
                    ),
                exit = fadeOut(animationSpec = tween(140)) +
                    scaleOut(
                        animationSpec = popupSpring,
                        targetScale = 0.22f,
                        transformOrigin = folderOrigin,
                    ),
            ) {
                openFolderItem?.let { folder ->
                    FolderPanel(
                        folder = folder,
                        apps = apps,
                        theme = selectedTheme,
                        useThemedIcons = useThemedIcons,
                        panelWidth = folderPanelWidth,
                        iconCenter = folderIconRect.center,
                        hidden = dragItem?.source == DragSource.Folder,
                        onAppClick = { packageName -> launchApp(context, packageName) },
                        onRename = { name -> renameFolder(openFolderSlot, name) },
                        onItemDragStart = { app, position ->
                            startAppDrag(app, DragSource.Folder, openFolderSlot, position)
                        },
                        onItemDragMove = { position -> handleAppDragMove(position) },
                        onItemDragEnd = { position -> handleAppDragEnd(position) },
                    )
                }
            }

            val canRemove = dragActive && dragItem?.source != DragSource.Drawer
            val removeTargetPad = with(density) { 20.dp.toPx() }
            val removeHovered = canRemove &&
                removeTargetBounds.inflate(removeTargetPad).contains(dragPosition)

            AnimatedVisibility(
                visible = canRemove,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .windowInsetsPadding(WindowInsets.statusBars)
                    .padding(top = 10.dp),
                enter = fadeIn(animationSpec = tween(120)) +
                    scaleIn(
                        animationSpec = popupSpring,
                        initialScale = 0.8f,
                    ),
                exit = fadeOut(animationSpec = tween(100)) +
                    scaleOut(
                        animationSpec = popupSpring,
                        targetScale = 0.9f,
                    ),
            ) {
                RemoveTarget(
                    theme = selectedTheme,
                    active = removeHovered,
                    modifier = Modifier.onGloballyPositioned { coordinates ->
                        removeTargetBounds = coordinates.boundsInWindow(clipBounds = false)
                    },
                )
            }

            if (appMenu != null) {
                androidx.compose.foundation.layout.Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.08f))
                        .clickable(
                            indication = null,
                            interactionSource = remember { MutableInteractionSource() },
                            onClickLabel = "Close app menu",
                        ) { appMenu = null },
                )
            }

            AnimatedVisibility(
                visible = appMenu != null,
                modifier = Modifier.offset {
                    IntOffset(appCardX.roundToInt(), appCardY.roundToInt())
                },
                enter = fadeIn(animationSpec = tween(120)) +
                    scaleIn(
                        animationSpec = popupSpring,
                        initialScale = 0.82f,
                        transformOrigin = TransformOrigin(1f, 0f),
                    ),
                exit = fadeOut(animationSpec = tween(120)) +
                    scaleOut(
                        animationSpec = popupSpring,
                        targetScale = 0.9f,
                        transformOrigin = TransformOrigin(1f, 0f),
                    ),
            ) {
                appMenu?.let { menuApp ->
                    val inDock = menuApp.packageName in dockItems
                    AppContextMenu(
                        app = menuApp,
                        theme = selectedTheme,
                        onInfo = {
                            openAppInfo(context, menuApp.packageName)
                            appMenu = null
                        },
                        onUninstall = {
                            uninstallApp(context, menuApp.packageName)
                            appMenu = null
                        },
                        onAddToHome = {
                            addAppToFirstFreeSlot(menuApp)
                            appMenu = null
                        },
                        dockLabel = if (inDock) "Remove from dock" else "Add to dock",
                        dockIcon = if (inDock) Icons.Outlined.Close else Icons.Filled.Add,
                        onDockAction = {
                            toggleDock(menuApp)
                            appMenu = null
                        },
                        onSizeChanged = { size -> appMenuSize = size },
                    )
                }
            }

            dragItem?.let { drag ->
                DraggingAppPreview(
                    app = drag.app,
                    position = dragPosition,
                    theme = selectedTheme,
                    useThemedIcons = useThemedIcons,
                )
            }

            if (settingsOpen) {
                HomeSettingsSheet(
                    theme = selectedTheme,
                    useThemedIcons = useThemedIcons,
                    onUseThemedIconsChange = { enabled -> setThemedIcons(enabled) },
                    onOpenWallpaperManager = {
                        settingsOpen = false
                        wallpaperManagerOpen = true
                    },
                    onDismiss = { settingsOpen = false },
                )
            }

            if (wallpaperManagerOpen) {
                WallpaperManagerSheet(
                    theme = selectedTheme,
                    wallpapers = wallpapers,
                    slots = wallpaperSlots,
                    selectedId = selectedWallpaper.id,
                    iconShape = iconShape,
                    accent = homeAccent,
                    font = homeFont,
                    onIconShapeChange = { shape ->
                        iconShape = shape
                        saveIconShape(context, shape)
                    },
                    onAccentChange = { accent ->
                        homeAccent = accent
                        saveHomeAccent(context, accent)
                    },
                    onFontChange = { font ->
                        homeFont = font
                        saveHomeFont(context, font)
                    },
                    onSelect = { wallpaper -> applyWallpaper(wallpaper) },
                    onSlotsChange = { next -> setWallpaperSlots(next) },
                    themeMode = themeMode,
                    onThemeModeChange = onThemeModeChange,
                    dockBackground = dockBackground,
                    onDockBackgroundChange = { enabled ->
                        dockBackground = enabled
                        saveDockBackground(context, enabled)
                    },
                    onImport = { wallpaper ->
                        val next = wallpapers + wallpaper
                        wallpapers = next
                        saveWallpapers(context, next)
                        if (wallpaperSlots.size < WallpaperSlotCount) {
                            setWallpaperSlots(wallpaperSlots + wallpaper.id)
                        }
                        applyWallpaper(wallpaper)
                    },
                    onRemove = { wallpaper ->
                        if (wallpapers.size > 1) {
                            val next = wallpapers - wallpaper
                            wallpapers = next
                            saveWallpapers(context, next)
                            deleteWallpaperFile(wallpaper)
                            setWallpaperSlots(wallpaperSlots.filter { it != wallpaper.id })
                            if (selectedWallpaper.id == wallpaper.id) {
                                applyWallpaper(next.first())
                            }
                        }
                    },
                    onMove = { from, to ->
                        if (from in wallpapers.indices && to in wallpapers.indices) {
                            val list = wallpapers.toMutableList()
                            list.add(to, list.removeAt(from))
                            wallpapers = list
                            saveWallpapers(context, list)
                        }
                    },
                    onDismiss = { wallpaperManagerOpen = false },
                )
            }

            if (widgetPickerOpen) {
                val availableSystemWidgets = remember { installedSystemWidgetProviders(context) }
                WidgetPickerSheet(
                    theme = selectedTheme,
                    selected = homeWidget,
                    enabledWidgets = enabledWidgets,
                    systemWidgets = availableSystemWidgets,
                    onSelect = { style ->
                        homeWidget = style
                        saveHomeWidgetStyle(context, style)
                        widgetPickerOpen = false
                    },
                    onToggleWidget = { widget, enabled ->
                        enabledWidgets = if (enabled) {
                            enabledWidgets + widget
                        } else {
                            enabledWidgets - widget
                        }
                        saveHomeWidgets(context, enabledWidgets)
                    },
                    onAddSystemWidget = { info ->
                        widgetPickerOpen = false
                        val host = SystemWidgetHost.get(context)
                        val manager = AppWidgetManager.getInstance(context)
                        val appWidgetId = host.allocateAppWidgetId()
                        if (manager.bindAppWidgetIdIfAllowed(appWidgetId, info.provider)) {
                            addSystemWidget(appWidgetId, info)
                        } else {
                            pendingSystemWidget = appWidgetId to info
                            val intent = Intent(AppWidgetManager.ACTION_APPWIDGET_BIND).apply {
                                putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
                                putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER, info.provider)
                            }
                            runCatching { systemWidgetBindLauncher.launch(intent) }
                                .onFailure {
                                    pendingSystemWidget = null
                                    host.deleteAppWidgetId(appWidgetId)
                                    scope.launch {
                                        snackbarHostState.showSnackbar(
                                            "Set M3L as your home app to add system widgets.",
                                        )
                                    }
                                }
                        }
                    },
                    onDismiss = { widgetPickerOpen = false },
                )
            }
        }
        }
    }
}

@Composable
private fun HomeContextMenu(
    selectedTheme: WallpaperTheme,
    wallpapers: List<HomeWallpaper>,
    selectedWallpaperId: String,
    onSelectWallpaper: (String) -> Unit,
    onWallpaperManager: () -> Unit,
    onStub: (String) -> Unit,
    onWidgets: () -> Unit,
    onSettings: () -> Unit,
    onSizeChanged: (IntSize) -> Unit,
) {
    val colorSpec = MaterialTheme.motionScheme.defaultEffectsSpec<Color>()
    val widthSpec = MaterialTheme.motionScheme.defaultSpatialSpec<Dp>()

    val cardColor by animateColorAsState(
        targetValue = selectedTheme.containerColor,
        animationSpec = colorSpec,
        label = "cardColor",
    )
    val rowColor by animateColorAsState(
        targetValue = selectedTheme.rowColor,
        animationSpec = colorSpec,
        label = "rowColor",
    )
    val inkColor by animateColorAsState(
        targetValue = selectedTheme.inkColor,
        animationSpec = colorSpec,
        label = "inkColor",
    )
    val accentColor by animateColorAsState(
        targetValue = selectedTheme.accentColor,
        animationSpec = colorSpec,
        label = "accentColor",
    )

    Surface(
        modifier = Modifier
            .fillMaxWidth(0.78f)
            .widthIn(max = 300.dp)
            .clip(RoundedCornerShape(28.dp))
            .onSizeChanged(onSizeChanged),
        shape = RoundedCornerShape(28.dp),
        color = cardColor,
        shadowElevation = 16.dp,
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(
                    8.dp,
                    Alignment.CenterHorizontally,
                ),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                wallpapers.forEach { wallpaper ->
                    WallpaperThumb(
                        wallpaper = wallpaper,
                        selected = selectedWallpaperId == wallpaper.id,
                        accentColor = accentColor,
                        widthSpec = widthSpec,
                        onClick = { onSelectWallpaper(wallpaper.id) },
                    )
                }
            }

            Spacer(Modifier.height(10.dp))

            val pillShape = RoundedCornerShape(4.dp)
            val lastPillShape = RoundedCornerShape(
                topStart = 4.dp,
                topEnd = 4.dp,
                bottomStart = 20.dp,
                bottomEnd = 20.dp,
            )

            MenuPill(
                label = "Wallpaper & style",
                icon = Icons.Outlined.Palette,
                shape = pillShape,
                rowColor = rowColor,
                inkColor = inkColor,
                onClick = onWallpaperManager,
            )
            Spacer(Modifier.height(2.dp))
            MenuPill(
                label = "Widgets",
                icon = Icons.Outlined.Widgets,
                shape = pillShape,
                rowColor = rowColor,
                inkColor = inkColor,
                onClick = onWidgets,
            )
            Spacer(Modifier.height(2.dp))
            MenuPill(
                label = "Apps list",
                icon = Icons.Outlined.Apps,
                shape = pillShape,
                rowColor = rowColor,
                inkColor = inkColor,
                onClick = { onStub("Apps list") },
            )
            Spacer(Modifier.height(2.dp))
            MenuPill(
                label = "Home settings",
                icon = Icons.Outlined.Settings,
                shape = lastPillShape,
                rowColor = rowColor,
                inkColor = inkColor,
                onClick = onSettings,
            )
        }
    }
}

@Composable
private fun WallpaperThumb(
    wallpaper: HomeWallpaper,
    selected: Boolean,
    accentColor: Color,
    widthSpec: androidx.compose.animation.core.FiniteAnimationSpec<Dp>,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val width by animateDpAsState(
        targetValue = if (selected) 96.dp else 44.dp,
        animationSpec = widthSpec,
        label = "thumbnailWidth",
    )

    androidx.compose.foundation.layout.Box(
        modifier = modifier
            .width(width)
            .height(88.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable(
                onClickLabel = "Use ${wallpaper.name} wallpaper",
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        WallpaperPreview(wallpaper = wallpaper, modifier = Modifier.fillMaxSize())
        if (selected) {
            androidx.compose.foundation.layout.Box(
                modifier = Modifier
                    .size(26.dp)
                    .clip(CircleShape)
                    .background(accentColor),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Filled.Check,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
    }
}

@Composable
private fun MenuPill(
    label: String,
    icon: ImageVector,
    shape: RoundedCornerShape,
    rowColor: Color,
    inkColor: Color,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .clip(shape)
            .background(rowColor)
            .clickable(onClickLabel = label, onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Spacer(Modifier.width(16.dp))
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = inkColor,
            modifier = Modifier.size(20.dp),
        )
        Spacer(Modifier.width(12.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge.copy(
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
            ),
            color = inkColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun RemoveTarget(
    theme: WallpaperTheme,
    active: Boolean,
    modifier: Modifier = Modifier,
) {
    val colorSpec = MaterialTheme.motionScheme.defaultEffectsSpec<Color>()
    val containerColor by animateColorAsState(
        targetValue = if (active) Color(0xFFB3261E) else theme.inkColor.copy(alpha = 0.88f),
        animationSpec = colorSpec,
        label = "removeTargetColor",
    )
    // Reads as white on the red target, and flips with the theme otherwise.
    val contentColor = if (active) Color.White else theme.containerColor
    val scale by animateFloatAsState(
        targetValue = if (active) 1.08f else 1f,
        animationSpec = spring(
            dampingRatio = 0.6f,
            stiffness = Spring.StiffnessMediumLow,
        ),
        label = "removeTargetScale",
    )

    Surface(
        modifier = modifier.graphicsLayer {
            scaleX = scale
            scaleY = scale
        },
        shape = CircleShape,
        color = containerColor,
        shadowElevation = 10.dp,
    ) {
        Row(
            modifier = Modifier
                .height(48.dp)
                .padding(horizontal = 20.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Outlined.Delete,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(20.dp),
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = "Remove",
                style = MaterialTheme.typography.labelLarge,
                color = contentColor,
            )
        }
    }
}

private enum class DragSource { Drawer, Home, Folder }

private data class DragItem(
    val app: AppInfo,
    val source: DragSource,
    val sourceSlot: Int = -1,
    val origin: Offset = Offset.Zero,
)


internal data class WallpaperTheme(
    val name: String,
    val base: List<Color>,
    val glows: List<Glow>,
    val containerColor: Color,
    val rowColor: Color,
    val inkColor: Color,
    val accentColor: Color,
)

internal data class Glow(
    val color: Color,
    val x: Float,
    val y: Float,
    val radius: Float,
    val alpha: Float,
)

